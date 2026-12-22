#!/bin/bash
set -e
cd "$(dirname "$0")"
export JAVA_HOME=$PWD/toolchain/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
BT=$PWD/sdk/build-tools/34.0.0
ANDROID_JAR=$PWD/sdk/platforms/android-34/android.jar
rm -rf build && mkdir -p build/compiled build/classes build/dex

echo "== aapt2 compile =="
$BT/aapt2 compile --dir app/res -o build/compiled/res.zip

echo "== aapt2 link =="
$BT/aapt2 link -o build/base.apk -I $ANDROID_JAR \
  --manifest app/AndroidManifest.xml \
  -A app/assets \
  build/compiled/res.zip

echo "== javac =="
javac -source 17 -target 17 -cp $ANDROID_JAR -d build/classes \
  app/src/com/desicut/app/MainActivity.java

echo "== d8 =="
$BT/d8 --lib $ANDROID_JAR --min-api 26 --output build/dex \
  $(find build/classes -name "*.class")

echo "== package =="
cd build && zip -q base.apk -j dex/classes.dex && cd ..
$BT/zipalign -f -p 4 build/base.apk build/aligned.apk

echo "== keystore =="
if [ ! -f debug.keystore ]; then
  keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
    -alias desicut -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=DesiCut Debug, O=DesiCut, C=IN"
fi

echo "== sign =="
$BT/apksigner sign --ks debug.keystore --ks-pass pass:android \
  --key-pass pass:android --out build/DesiCut.apk build/aligned.apk

echo "== verify =="
$BT/apksigner verify --verbose build/DesiCut.apk
$BT/aapt2 dump badging build/DesiCut.apk | head -8
ls -la build/DesiCut.apk
unzip -l build/DesiCut.apk | grep -E "classes.dex|index.html|ic_launcher" | head
