# EcoPulse – Smart Water & Electricity Conservation Platform

## Building the Android APK

### Option 1: Automatic Download via GitHub Actions (No Local Setup)
1. Push this repository from AI Studio to GitHub.
2. Open your repository on GitHub and click the **Actions** tab.
3. Select the **Build EcoPulse APK** workflow run.
4. Scroll down to **Artifacts** and download **EcoPulse-debug-apk** (`app-debug.apk`).

### Option 2: Build Locally (Android Studio / CLI)
1. Decode the debug keystore so Google Sign-In matches your Firebase SHA-1 fingerprint:
   - **macOS / Linux:** `base64 -d debug.keystore.base64 > debug.keystore`
   - **Windows (PowerShell):** `[IO.File]::WriteAllBytes("debug.keystore", [Convert]::FromBase64String((Get-Content debug.keystore.base64 -Raw)))`
2. Build the APK:
   - `./gradlew :app:assembleDebug` (Windows: `gradlew.bat :app:assembleDebug`)
3. Install `app/build/outputs/apk/debug/app-debug.apk` on Android 7.0+ (API 24+).
