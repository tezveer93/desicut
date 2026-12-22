package com.desicut.app;

import android.Manifest;
import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {

    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;
    private static final int FILE_CHOOSER_REQUEST = 1001;
    private static final int PERMISSION_REQUEST = 1002;

    // JS injected into the page: intercept blob:/data: downloads (the web app
    // exports via blob URL + a[download]) and stream them to AndroidBridge
    // in base64 chunks so large videos do not blow up memory.
    private static final String DOWNLOAD_HOOK_JS =
        "(function(){" +
        " if(window.__desicutHook) return; window.__desicutHook=true;" +
        " document.addEventListener('click',function(e){" +
        "  var a=e.target.closest?e.target.closest('a'):null;" +
        "  if(!a) return;" +
        "  var href=a.getAttribute('href')||'';" +
        "  if(href.indexOf('blob:')!==0 && href.indexOf('data:')!==0) return;" +
        "  e.preventDefault(); e.stopPropagation();" +
        "  var name=a.getAttribute('download')||'desicut-export.mp4';" +
        "  fetch(href).then(function(r){return r.blob();}).then(function(blob){" +
        "   var mime=blob.type||'application/octet-stream';" +
        "   AndroidBridge.beginSave(name,mime);" +
        "   var CHUNK=512*1024, off=0;" +
        "   function next(){" +
        "    if(off>=blob.size){ AndroidBridge.endSave(); return; }" +
        "    var slice=blob.slice(off,off+CHUNK); off+=CHUNK;" +
        "    var fr=new FileReader();" +
        "    fr.onload=function(){" +
        "     var s=fr.result; var i=s.indexOf(',');" +
        "     AndroidBridge.appendChunk(i>=0?s.substring(i+1):s);" +
        "     next();" +
        "    };" +
        "    fr.onerror=function(){ AndroidBridge.failSave('read error'); };" +
        "    fr.readAsDataURL(slice);" +
        "   }" +
        "   next();" +
        "  }).catch(function(err){ AndroidBridge.failSave(String(err)); });" +
        " },true);" +
        "})();";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},
                    PERMISSION_REQUEST);
        }

        webView = new WebView(this);
        webView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(webView);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        // Cache storage (model files) needs a secure-ish origin; file:// in
        // WebView supports Cache API in modern Chrome WebView builds.

        webView.addJavascriptInterface(new DownloadBridge(), "AndroidBridge");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view,
                                                  WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (url.startsWith("file://") || url.startsWith("blob:")
                        || url.startsWith("data:") || url.startsWith("about:")) {
                    return false;
                }
                // External links open in the system browser.
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception ignored) { }
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                view.evaluateJavascript(DOWNLOAD_HOOK_JS, null);
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view,
                                             ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                        "video/*", "audio/*", "image/*"});
                intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                try {
                    startActivityForResult(
                            Intent.createChooser(intent, "Video / Audio / Photo chuno"),
                            FILE_CHOOSER_REQUEST);
                } catch (Exception e) {
                    filePathCallback = null;
                    Toast.makeText(MainActivity.this,
                            "File picker nahi khula", Toast.LENGTH_SHORT).show();
                    return false;
                }
                return true;
            }

            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> {
                    // Grant mic (voice captions / voiceover). Camera not used.
                    java.util.List<String> grant = new java.util.ArrayList<>();
                    for (String r : request.getResources()) {
                        if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r)) {
                            grant.add(r);
                        }
                    }
                    if (!grant.isEmpty()) {
                        request.grant(grant.toArray(new String[0]));
                    } else {
                        request.deny();
                    }
                });
            }
        });

        webView.setDownloadListener((url, userAgent, contentDisposition,
                                     mimeType, contentLength) -> {
            // http(s) downloads go to the system browser / download manager.
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Exception ignored) { }
        });

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
        } else {
            webView.loadUrl("file:///android_asset/index.html");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST && filePathCallback != null) {
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int n = data.getClipData().getItemCount();
                    results = new Uri[n];
                    for (int i = 0; i < n; i++) {
                        results[i] = data.getClipData().getItemAt(i).getUri();
                    }
                } else if (data.getData() != null) {
                    results = new Uri[]{data.getData()};
                }
            }
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) webView.saveState(outState);
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    /** Receives exported files from the web app in base64 chunks. */
    public class DownloadBridge {
        private OutputStream out;
        private Uri pendingUri;
        private String fileName;

        @JavascriptInterface
        public synchronized void beginSave(String name, String mime) {
            closeQuietly();
            fileName = (name == null || name.trim().isEmpty())
                    ? "desicut-export.mp4" : name.trim();
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                    cv.put(MediaStore.Downloads.MIME_TYPE,
                            mime == null ? "application/octet-stream" : mime);
                    cv.put(MediaStore.Downloads.RELATIVE_PATH,
                            Environment.DIRECTORY_DOWNLOADS + "/DesiCut");
                    cv.put(MediaStore.Downloads.IS_PENDING, 1);
                    pendingUri = getContentResolver().insert(
                            MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (pendingUri != null) {
                        out = getContentResolver().openOutputStream(pendingUri);
                    }
                }
                if (out == null) {
                    // Fallback: app-specific external dir (no permission needed)
                    File dir = new File(getExternalFilesDir(
                            Environment.DIRECTORY_DOWNLOADS), "DesiCut");
                    if (!dir.exists()) dir.mkdirs();
                    File f = new File(dir, fileName);
                    out = new FileOutputStream(f);
                    pendingUri = null;
                }
                toast("Save ho raha hai: " + fileName);
            } catch (Exception e) {
                toast("Save shuru nahi hua: " + e.getMessage());
            }
        }

        @JavascriptInterface
        public synchronized void appendChunk(String base64) {
            if (out == null || base64 == null) return;
            try {
                out.write(Base64.decode(base64, Base64.DEFAULT));
            } catch (Exception e) {
                toast("Save me dikkat: " + e.getMessage());
            }
        }

        @JavascriptInterface
        public synchronized void endSave() {
            closeQuietly();
            if (pendingUri != null && Build.VERSION.SDK_INT >= 29) {
                try {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Downloads.IS_PENDING, 0);
                    getContentResolver().update(pendingUri, cv, null, null);
                } catch (Exception ignored) { }
                pendingUri = null;
            }
            toast("Save ho gaya: Downloads/DesiCut/" + fileName);
        }

        @JavascriptInterface
        public synchronized void failSave(String error) {
            closeQuietly();
            if (pendingUri != null) {
                try { getContentResolver().delete(pendingUri, null, null); }
                catch (Exception ignored) { }
                pendingUri = null;
            }
            toast("Export save nahi hua: " + error);
        }

        private void closeQuietly() {
            if (out != null) {
                try { out.flush(); out.close(); } catch (Exception ignored) { }
                out = null;
            }
        }

        private void toast(final String msg) {
            runOnUiThread(() -> Toast.makeText(
                    MainActivity.this, msg, Toast.LENGTH_LONG).show());
        }
    }
}
