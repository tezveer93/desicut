# DesiCut ✂️🇮🇳

**Free Indian video editor — Hinglish captions ke saath, bina watermark.**

DesiCut is a free video editor made for Indian creators. One core runs everywhere:
Android app, Web, and PC (Mac later, based on user response).

## Features

- 🎬 Multi-clip timeline — trim handles, split, speed (1.2x), overlay PiP
- 🗣️ **One-click Auto Captions** — on-device Whisper, forced Hindi → Roman Hinglish
  - 12 caption languages: Hindi (Hinglish/Devanagari), English, Urdu, Bengali,
    Tamil, Telugu, Marathi, Gujarati, Punjabi, Kannada, Malayalam
  - Word correction for tech terms (hard disk, Windows, video…)
  - Caption effects: Karaoke, Pop, Glow, Typewriter, Highlight Box, Stroke+Shadow
  - Works offline after the first model download
- 🎵 AI music (copyright-free, mood-based) + sound library + social CTA stickers
- 🔇 Silence auto-cut, background-noise removal, loudness normalize (-14 LUFS)
- 🖼️ Cover maker, filters, color tools, text/stickers with animations
- 📤 Watermark-free export (H.264 MP4), Shorts/Reels/YouTube/WhatsApp presets
- 👤 Guest entry — no fake login (real mobile login coming later)

## Project structure

```
desicut/
├── web/
│   └── index.html        # The whole editor — single self-contained file
└── android/
    ├── AndroidManifest.xml
    ├── assets/index.html # Same editor, bundled in the APK
    ├── src/              # MainActivity (WebView wrapper)
    ├── res/              # Desi-style launcher icons
    └── build.sh          # Manual APK build (aapt2 → javac → d8 → apksigner)
```

## Run it

- **Web/PC:** open `web/index.html` in Chrome — bas, chal gaya.
- **Android:** install the APK from Releases, or build it:
  needs JDK 17 + Android SDK (platform 34, build-tools 34.0.0), then
  `cd android && bash build.sh` (paths at the top of the script may need adjusting).

> Pehli baar Auto Caption chalane par internet lagega (caption model download
> hoga), uske baad offline chalega.

## Roadmap

- [x] Android app (APK)
- [ ] Web publish + PC version
- [ ] User analytics + in-app feedback (data stays with the owner)
- [ ] Real mobile-number login
- [ ] Play Store release
- [ ] Mac version (user response dekh kar)

## Feedback

Kami dikhe to Issue kholo — ek-ek karke batao, fix hoga. 🙏

## License

License abhi owner tay karega (TBD).
