<p align="center">
  <img src="assets/app_logo.png" width="128" height="128" alt="CLOUD Liquid Glass Logo" />
</p>

<h1 align="center">CLOUD — Liquid Glass Edition</h1>

<p align="center">
  Android File Manager &amp; Multi-Account Google Drive Studio redesigned with an iOS 26-inspired <strong>Liquid Glass</strong> design system, live GPU backdrop refraction, and a fluid water-style floating navigation dock.
</p>

---

## App Identity & Signing

| Field | Value |
| --- | --- |
| **App Name** | `CLOUD` |
| **Package Name (`applicationId`)** | `com.pratikverma.clouddrive` |
| **Internal Namespace** | `com.glarry.filemanager` |
| **Version** | `1.0.0` (`versionCode = 1`) |
| **Min / Target / Compile SDK** | `26` (Android 8.0+) / `36` / `36` |
| **Debug APK SHA-1** | `3E:E6:4E:9A:29:E3:77:4A:01:32:40:C8:16:6E:D3:8B:33:6A:72:FF` |
| **Debug APK SHA-256** | `D6:87:92:EE:D1:E0:E0:1E:D9:98:08:7D:4C:C4:C8:95:F9:D9:8B:45:7A:45:D5:D2:B8:86:21:F8:BA:4E:DE:89` |

*(Update the Android OAuth client in Google Cloud Console with package name `com.pratikverma.clouddrive` and the SHA-1 fingerprint above to enable Google Drive sign-in.)*

---

## Liquid Glass Design Highlights

Inspired by Kotlin Multiplatform's [iOS 26 Liquid Glass navigation & Compose Liquid Glass guidance](https://kotlinlang.org/docs/multiplatform/ios-liquid-glass.html):

- **Water-Style Floating Navigation Dock (`LiquidWaterNavBar`)**
  - Suspended translucent capsule floating above system gesture bars (`navigationBarsPadding`).
  - Live `GraphicsLayer` backdrop capture so scrolling photos, lists, and aurora orbs blur and refract directly underneath.
  - **Interactive Water-Droplet Lens**: supports both tap **and** horizontal drag-to-scrub across all 6 tabs with spring physics, squash-and-stretch fluid deformation, specular bubble highlights, and haptic detents.
  - **Scroll-to-Minimize**: smoothly morphs into a compact sleek pill when scrolling down and re-expands on upward scroll (mirroring `.tabBarMinimizeBehavior(.automatic)`).
- **AGSL Optical Lens Refraction Shader (Android 13+ / API 33+)**
  - Custom `RuntimeShader` implementing signed-distance-field (`sdRoundedBox`) bezel normals, Snell-inspired edge magnification, subtle RGB chromatic prism dispersion, and diagonal Fresnel specular highlights chained with `RenderEffect.createBlurEffect`.
  - Graceful RenderEffect frosted blur on Android 12 (API 31–32) and rich layered translucent glass on Android 8–11 (API 26–30).
- **Cohesive Color Palette — "Arctic Sapphire & Glacial Aurora"**
  - **Light:** Glacial Pearl (`#ECF3FC`), Electric Sapphire (`#0066FF`), Arctic Cyan (`#06B6D4`), Seafoam Teal (`#2DD4BF`).
  - **Dark:** Midnight Abyss (`#060B16`), Luminous Sky (`#38BDF8`), Bioluminescent Teal (`#2DD4BF`).
  - **AMOLED:** True OLED Black (`#000000`) with subtle crystal rim glints.
  - Full Material You wallpaper-adaptive aurora tint support on Android 12+.
- **Complete Liquid Glass Component Kit**
  - `LiquidAmbientBackground`, `LiquidGlassSurface`, `LiquidGlassTopBar`, `LiquidGlassSegmentedTabs` (sliding water-droplet tabs), `LiquidGlassSearchBar`, `LiquidGlassIconButton`, `LiquidGlassPillButton`, `LiquidGlassChip`, `LiquidGlassProgressBar`, `LiquidGlassBrandMark`, plus glass-styled cards, dialogs, bottom sheets, file rows, and media grids across every screen.
- **Bespoke App Logo**
  - Custom 3D translucent crystal cloud + folder emblem with prism edge caustics and matching sapphire-to-teal aurora gradient (`assets/app_logo.png`, adaptive icon + all mipmap densities `mdpi`–`xxxhdpi`).

---

## Core Features

- **Home:** Liquid storage hero card, 10 frosted category shortcuts, Google Drive account cards, recent photo reel, and recently opened files.
- **Gallery:** Local & Google Drive photos/videos with water-droplet segmented tabs (`All` / `Photos` / `Videos` / `Drive`), drag-select, share, delete, and offline Drive previews.
- **Files:** Local & SAF browsing, frosted breadcrumb pills, quick-link chips, grid/list toggle, sorting, search, rename, copy/cut/paste, ZIP extraction, and floating glass Paste pill.
- **Drives (Google Drive):** Multi-account Google Drive, browse, upload, download, move/copy, create folders, rename, share links, offline index sync, phone backup, and Drive trash.
- **Projects & Duplicates:** Auto-detect Android, Node.js, Python, Rust, and Go projects, built-in dark glass code viewer, and SHA-256 duplicate finder.
- **Apps, Transfers, Trash, Viewers & Settings:** APK manager/backup, WorkManager transfer queue, 30-day recoverable Trash, Media3 video/audio players, and theme controls.

---

## Build & Run Locally

```bash
# Run unit tests & build Debug APK
./gradlew testDebugUnitTest assembleDebug

# Install via ADB
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.pratikverma.clouddrive/com.glarry.filemanager.MainActivity
```

---

## Automated GitHub Actions APK Release

This repository includes [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml):

- Runs on every **push to `main`**, every **`v*` tag**, or manually via **Actions → Build APK & Publish Release → Run workflow**.
- Runs `./gradlew testDebugUnitTest`, builds the APK, extracts **SHA-1** and **SHA-256** fingerprints with `apksigner`, uploads the APK artifact, and **automatically creates a GitHub Release with the APK attached** and fingerprints in the release notes.

### Optional: Signed Release APKs in CI

Add these **Repository Secrets** under **Settings → Secrets and variables → Actions**:
- `KEYSTORE_BASE64`: Base64-encoded `.jks` keystore (`base64 -w0 release.jks`)
- `KEYSTORE_PASSWORD`: Keystore password
- `KEY_ALIAS`: Key alias
- `KEY_PASSWORD`: Key password

When set, the workflow automatically builds and attaches both the signed `release` APK and `debug` APK.

---

## Google Drive OAuth Setup

1. Create or open a project in [Google Cloud Console](https://console.cloud.google.com/) and enable **Google Drive API**.
2. Configure **OAuth consent screen** with scope `https://www.googleapis.com/auth/drive`.
3. Create **Credentials → OAuth client ID → Android**:
   - **Package name:** `com.pratikverma.clouddrive`
   - **SHA-1 fingerprint:** from the table above (or `apksigner verify --print-certs <apk>`).

---

*Based on [TechGpt-X/Cloud-Drive](https://github.com/TechGpt-X/Cloud-Drive), redesigned with Liquid Glass UI, new branding, new package ID, and automated CI releases.*
