# CLOUD — Android File Manager & Drive Studio

**CLOUD** is an Android file manager and multi-account Google Drive client built with Kotlin, Jetpack Compose, Material 3, Room, WorkManager, Coil, and Media3.

- **App Name:** `CLOUD`
- **Package Name (`applicationId`):** `com.cloud.filemanager`
- **Internal Source Namespace:** `com.glarry.filemanager` (FileProvider authority resolves to `com.cloud.filemanager.fileprovider`)
- **Version:** `1.0.0` (`versionCode = 1`)
- **No backend server or `.env` files required** — local browsing stays on device, and Google Drive connects directly via Google Play Services Auth & Drive API v3.

---

## Quick AI Setup Prompt (Clone, Rebrand, Sign, Build & Get SHA-1)

Copy and paste the prompt below into any AI coding assistant (e.g., Antigravity, Cursor, Claude Code, Copilot). It will pull the source code, ask you for your custom app name, package name, and signing preference, build the APK, verify the signing SHA-1, and guide you through Google Sign-In / Drive OAuth setup.

````markdown
You are a senior Android engineer. Set up, customize, sign, and build the Android app from this repository:

Source repo: https://github.com/TechGpt-X/Cloud-Drive.git

### Step 1: Fetch source & inspect environment
1. Clone `https://github.com/TechGpt-X/Cloud-Drive.git` (or use the current workspace if it is already cloned).
2. Check that JDK 17, Android SDK (`platforms;android-36`, `build-tools;36.x`, `platform-tools`), `keytool`, and `apksigner` / `aapt2` are available. Report anything missing before building.
3. Do NOT hardcode or commit any secrets, passwords, `local.properties`, `keystore.properties`, `*.jks`, or `*.keystore` files.

### Step 2: Ask me BEFORE editing or building
Stop and ask me for:
1. **Custom App Name** (e.g., `MyDrive`) — and confirm whether to rename:
   - Only the launcher label (`app_name` in `strings.xml`), OR
   - The launcher label **plus** all user-facing `"CLOUD"` text (splash, onboarding, home, drives, settings, projects, share sheet, notifications, and `Downloads/<APP_NAME>` folders).
2. **Custom Package Name (`applicationId`)** — must be valid Android format with at least two dot-separated lowercase segments (e.g., `com.yourname.drive`).
3. **Signing Mode**:
   - **Debug keystore** (default/fastest for personal testing), OR
   - **Release keystore** (either use my existing `.jks`/`.keystore` or generate a new one locally and configure `keystore.properties` privately).
4. **Google Sign-In / Drive OAuth setup** — confirm if you want step-by-step guidance to connect Google Drive sign-in after the build (and whether you want me to install and launch the APK on a connected phone via `adb` once built).

### Step 3: Apply the custom name & package name
Keep the internal Kotlin `namespace = "com.glarry.filemanager"` unchanged so the project compiles cleanly (`FileProvider` uses `${applicationId}.fileprovider` automatically).
- Always update:
  - `app/build.gradle.kts` → `applicationId`
  - `settings.gradle.kts` → `rootProject.name`
  - `app/src/main/res/values/strings.xml` → `app_name`
  - `app/src/main/java/com/glarry/filemanager/data/transfer/ShareUploadService.kt` → `CANCEL` action constant (`<NEW_PACKAGE>.CANCEL_SHARED_UPLOAD`)
- If I chose to rename all visible `"CLOUD"` brand text, also update only the app-brand `"CLOUD"` strings (do NOT touch unrelated enums in `domain/model/Enums.kt` or `domain/model/StorageItem.kt`) in:
  - `MainActivity.kt`
  - `core/common/FileActions.kt`
  - `data/backup/PhoneBackupWorker.kt`
  - `data/drive/GoogleDriveProvider.kt`
  - `data/local/TrashOperationJournal.kt`
  - `data/transfer/ShareUploadService.kt`
  - `data/transfer/TransferManager.kt`
  - `data/transfer/TransferWorker.kt`
  - `feature/apps/AppsViewModel.kt`
  - `feature/category/CategoryViewModel.kt`
  - `feature/drives/DrivesScreen.kt`
  - `feature/home/HomeScreen.kt`
  - `feature/onboarding/OnboardingScreen.kt`
  - `feature/projects/ProjectsScreen.kt`
  - `feature/settings/SettingsScreen.kt`
  - `feature/share/ShareUploadActivity.kt`
  - `feature/splash/SplashScreen.kt`
- Create `local.properties` pointing to the local Android SDK if missing.

### Step 4: Sign, build & test the APK
- For **Debug**: run `./gradlew assembleDebug testDebugUnitTest` (or `.\gradlew.bat` on Windows).
- For **Release**: ensure `keystore.properties` is configured privately (never print passwords in logs or commit it), then run `./gradlew assembleRelease testDebugUnitTest`.
- Fix any build errors without changing app behavior.

### Step 5: Verify & return final output
Use `aapt2 dump badging <apk>` and `apksigner verify --print-certs <apk>` to verify the built APK, then return a clear summary with:
- **App Name** (actual label from the APK)
- **Package Name (`applicationId`)** (actual package from the APK)
- **APK Path & Size**
- **Signing SHA-1 Fingerprint** (colon-separated uppercase format ready for Google Cloud Console)
- **Signing SHA-256 Fingerprint**
- **Unit Test Results**
- **Google Drive Sign-In (OAuth 2.0) Setup Steps** using my exact new Package Name and SHA-1:
  1. Enable **Google Drive API** in Google Cloud Console.
  2. Configure the OAuth consent screen with scope `https://www.googleapis.com/auth/drive` (and add my email under **Test users** if in Testing mode).
  3. Create an **Android OAuth Client ID** with my new **Package Name** and **SHA-1**.
  4. Sign in inside the app under **Drives**.
````

---

## Features

- **Animated Splash & Onboarding:** Custom Compose splash animation with monoline folder drawing, light/dark/AMOLED support, one-time onboarding, skippable storage permission gate, and one-time notification prompt.
- **Home:** Storage usage overview, category shortcuts, Google Drive summary card, recent photos, and recently opened files.
- **Gallery:** Local and Google Drive photos/videos with `All` / `Photos` / `Videos` tabs, multi-select, share, delete, and offline Drive preview caching.
- **Files:** Local directory browsing, breadcrumbs, grid/list toggle, sorting, search, new folder, rename, copy/cut/paste with conflict resolution, file details, safe ZIP extraction, and Storage Access Framework (SAF) folders.
- **Drives (Google Drive):** Multiple Google accounts, browse, upload, download, create folder, rename, move, copy, share link, trash/restore/delete permanently, offline index sync, and phone backup.
- **Projects & Duplicates:** Auto-detects Android, Node.js, Python, Rust, and Go project roots, built-in code/text viewer, and SHA-256 duplicate file finder.
- **Apps:** Browse installed apps and APK files, back up APKs to `Downloads/CLOUD/APKs`, share, install, and uninstall.
- **Transfers & Share-to-Drive:** Persistent WorkManager transfer queue with progress notifications, retry/cancel support, and `SEND` / `SEND_MULTIPLE` share sheet integration.
- **Trash:** Hidden 30-day recoverable local trash with undo, journaled recovery, MediaStore trash, and Drive trash.
- **Built-in Viewers & Settings:** Image/video viewer (Media3 ExoPlayer + zoomable image), audio player, code/text reader, and theme settings (System, Light, Dark, AMOLED, dynamic wallpaper colors, hidden files, cache, privacy).

---

## Tech Stack

| Component | Version |
| --- | --- |
| Kotlin | `2.0.20` |
| Android Gradle Plugin | `8.10.1` |
| Gradle Wrapper | `8.11.1` |
| Java / JVM Target | `17` |
| Compile / Target SDK | `36` |
| Min SDK | `26` (Android 8.0+) |
| Jetpack Compose BOM | `2024.10.00` |
| Navigation Compose | `2.8.3` |
| Room | `2.6.1` |
| WorkManager | `2.9.1` |
| Coil | `2.7.0` |
| Media3 ExoPlayer | `1.4.1` |
| Google Play Services Auth | `21.2.0` |
| Google Drive API | `v3-rev20260428-2.0.0` |

---

## Prerequisites

- **JDK 17** (e.g., Eclipse Temurin 17 or Android Studio bundled JBR)
- **Android SDK** with:
  - `platforms;android-36`
  - `build-tools;36.0.0` (or matching 36.x)
  - `platform-tools` (`adb`)
- **Android Studio** (recommended) or command-line build via the included Gradle wrapper (`gradlew` / `gradlew.bat`)

---

## Local Setup & Build

### 1. Clone the repository

```bash
git clone https://github.com/TechGpt-X/Cloud-Drive.git
cd Cloud-Drive
```

### 2. Configure Android SDK path

If you open the project in Android Studio, `local.properties` is generated automatically.

For command-line builds, ensure `ANDROID_HOME` is set or create `local.properties` in the project root (ignored by Git):

- **Windows:**
  ```properties
  sdk.dir=C\:\\Users\\YOUR_USER\\AppData\\Local\\Android\\Sdk
  ```
- **macOS:**
  ```properties
  sdk.dir=/Users/YOUR_USER/Library/Android/sdk
  ```
- **Linux:**
  ```properties
  sdk.dir=/home/YOUR_USER/Android/Sdk
  ```

### 3. Build Debug APK & Run Unit Tests

- **Windows (PowerShell / CMD):**
  ```powershell
  .\gradlew.bat assembleDebug testDebugUnitTest
  ```
- **macOS / Linux:**
  ```bash
  ./gradlew assembleDebug testDebugUnitTest
  ```

The debug APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### 4. Install & Launch on an Android Device

Enable **Developer options** and either **USB debugging** or **Wireless debugging** on your phone, then run:

```bash
# If using Wireless debugging (replace IP:PORT with your device's values)
adb connect <PHONE_IP>:<PORT>

# Install the debug APK
adb install -r app/build/outputs/apk/debug/app-debug.apk

# Launch the app
adb shell am start -n com.cloud.filemanager/com.glarry.filemanager.MainActivity
```

*(Or simply click **Run** in Android Studio.)*

---

## Google Drive API & OAuth 2.0 Setup

Local file management works immediately without any Google Cloud configuration. To enable **Google Drive sign-in, sync, backup, and Share-to-Drive**, configure an Android OAuth client in Google Cloud Console:

### 1. Create a Google Cloud Project & Enable Drive API

1. Open [Google Cloud Console](https://console.cloud.google.com/).
2. Create or select a project.
3. Go to **APIs & Services → Library**, search for **Google Drive API**, and click **Enable**.

### 2. Configure the OAuth Consent Screen

1. Go to **Google Auth Platform** (or **APIs & Services → OAuth consent screen**).
2. Configure the app name (`CLOUD`), support email, and audience (**External** for personal Google accounts).
3. Under **Data Access / Scopes**, add:
   ```text
   https://www.googleapis.com/auth/drive
   ```
4. If the app is in **Testing** mode, add your Google email address under **Test users**.

### 3. Get Your Signing Key SHA-1 Fingerprint

Use the SHA-1 of the exact keystore that signs the APK you install.

**Debug keystore:**

- **Windows (PowerShell):**
  ```powershell
  keytool -list -v -keystore "$env:USERPROFILE\.android\debug.keystore" -alias androiddebugkey -storepass android -keypass android
  ```
- **macOS / Linux:**
  ```bash
  keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android
  ```

**Or verify directly from a built APK:**

```bash
apksigner verify --print-certs app/build/outputs/apk/debug/app-debug.apk
```

Copy the **SHA-1** fingerprint value.

### 4. Create the Android OAuth Client ID

1. Go to **APIs & Services → Credentials → Create Credentials → OAuth client ID**.
2. Select **Application type: Android**.
3. Set:
   - **Package name:** `com.cloud.filemanager`
   - **SHA-1 certificate fingerprint:** the SHA-1 copied from Step 3
4. Click **Create**.

> No `google-services.json` or client secret needs to be embedded in this app. Google Play Services Auth matches the app's package name and signing SHA-1 directly. If you build a **release** APK/AAB later, add another Android OAuth client (or update the SHA-1) for your release keystore.

---

## Release Signing Setup

Debug builds work out of the box. Release builds require a real signing keystore enforced by the `validateReleaseSigning` Gradle task.

1. Generate a keystore (keep it private and never commit it):
   ```bash
   keytool -genkeypair -v -keystore cloud-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias cloud
   ```
2. Copy `keystore.properties.example` to `keystore.properties` (already in `.gitignore`) and fill in your credentials:
   ```properties
   storeFile=path/to/cloud-release.jks
   storePassword=your-store-password
   keyAlias=cloud
   keyPassword=your-key-password
   ```
3. Register the release keystore's SHA-1 in Google Cloud Console (see above).
4. Build the release APK or AAB:
   ```bash
   ./gradlew assembleRelease
   # or
   ./gradlew bundleRelease
   ```

---

## Verification & Testing

- **Unit tests** (`34` tests across backup rules, file operations, fault injection, progress formatting, trash journal, verified stream copying, and ZIP safety):
  ```bash
  ./gradlew testDebugUnitTest
  ```
- **Room migration tests** (requires a connected device or emulator):
  ```bash
  ./gradlew connectedDebugAndroidTest
  ```

---

## Project Structure

```text
app/src/main/java/com/glarry/filemanager/
├── GlarryApp.kt                # Application setup, Coil ImageLoader, periodic trash cleanup
├── MainActivity.kt             # Splash, onboarding, permissions, navigation host
├── core/
│   ├── common/                 # File actions, formatters, path utilities
│   ├── design/                 # Color palettes, theme, typography, motion, shared UI
│   ├── navigation/             # Bottom bar routes
│   ├── network/                # Connectivity monitor
│   ├── permissions/            # Storage & media permission helpers
│   └── preferences/            # App preferences
├── data/
│   ├── apps/                   # Installed apps & APK provider
│   ├── backup/                 # Phone backup rules, receipts, WorkManager worker
│   ├── drive/                  # Google Drive Auth, sync, provider, offline previews
│   ├── local/                  # Local/SAF storage, Room DB, Trash manager & journal
│   ├── repository/             # Unified file repository
│   └── transfer/               # Persistent transfer queue & Share-to-Drive service
├── domain/
│   ├── model/                  # Domain models & enums
│   ├── operations/             # Clipboard, verified file copy/move operations
│   └── usecase/                # Project detector, duplicate scanner, ZIP inspector
└── feature/                    # Compose screens & ViewModels (splash, onboarding, home,
                                # gallery, files, drives, projects, apps, category,
                                # transfers, trash, preview, share, settings)
```

---

## License / Notes

- Keep `local.properties`, `keystore.properties`, `*.jks`, and `*.keystore` out of version control (already excluded in `.gitignore`).
- The codebase keeps the internal Kotlin package/namespace `com.glarry.filemanager` for compatibility while shipping with app name `CLOUD` and Android `applicationId` `com.cloud.filemanager`.
