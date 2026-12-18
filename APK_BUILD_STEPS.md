# APK Build Steps — Biue Chat

Biue Chat is a native **Kotlin + Jetpack Compose** Android application (`applicationId`: `com.aistudio.biuechat.vmwvcx`) using Gradle Kotlin DSL.

---

## Option 1: Build Automatically via GitHub Actions (No Local Android Studio Required)
1. Push this repository to GitHub (`main` or `master`, or trigger **Actions -> Build Biue Chat Android APK -> Run workflow**).
2. Download the compiled **`biue-chat-debug-apk`** (`app-debug.apk`) from the workflow run's **Artifacts** section.
3. *(Optional)* To also produce a signed Release APK in CI, add these GitHub Repository Secrets:
   - `ANDROID_KEYSTORE_BASE64`: Base64-encoded `.jks` upload keystore (with key alias `upload`)
   - `STORE_PASSWORD`: Keystore password
   - `KEY_PASSWORD`: Key password

---

## Option 2: Build Locally via Command Line (CLI)
**Prerequisites:** JDK 17+ and Android SDK Platform 37 (`ANDROID_SDK_ROOT` configured).

1. **Build Debug APK** (signed with `debug.keystore` matching your provisioned Firebase SHA-1):
   ```bash
   ./gradlew assembleDebug
   ```
   Output: `app/build/outputs/apk/debug/app-debug.apk`

2. **Build Signed Release APK**:
   ```bash
   export KEYSTORE_PATH="$(pwd)/my-upload-key.jks"
   export STORE_PASSWORD="your-store-password"
   export KEY_PASSWORD="your-key-password"
   ./gradlew assembleRelease
   ```
   Output: `app/build/outputs/apk/release/app-release.apk`

3. **Install onto an Android device** (with USB Debugging enabled):
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

---

## Option 3: Build in Android Studio
1. Open the project root folder in **Android Studio** (Ladybug or newer) and wait for Gradle Sync to finish.
2. Verify `app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml` are present.
3. Select **Build -> Build Bundle(s) / APK(s) -> Build APK(s)** (or **Generate Signed Bundle / APK** for release).

---

## Token & Backend Safety Notes
- `tokenBalance` updates, message/call deductions (`10` / `25` / `100` tokens), and `+500,000` reward claims run inside **atomic Firestore transactions** (`db.runTransaction`) in `BiueRepository.kt`.
- All 3 rewarded links (`https://uplcm.com/4/12381511`, `https://uplcm.com/4/12381510`, `https://uplcm.com/4/12401961`) enforce a 24-hour cooldown unless **Dev/Test Verify Mode** is toggled on in Wallet.
- **Production hardening recommendation:** Before distributing a public store release, move `markLinkCompleted` and `claimLinkReward` into a Firebase Cloud Function triggered by verified postback webhooks from your reward-link provider, and lock `tokenBalance` from direct client updates in `firestore.rules`.

---

## Manual Steps Before Installing & Testing the APK
1. **Google Sign-In SHA-1 Match:**
   - The debug build uses `debug.keystore` whose SHA-1 (`DF:C3:51:8D:B6:71:F9:D1:FE:48:45:7B:BA:1E:45:42:A0:FA:44:92`) is already registered in `app/google-services.json`.
   - If you build on another machine with a different `debug.keystore` or release `.jks`, add that keystore's SHA-1 & SHA-256 fingerprints in the **Firebase Console -> Project Settings -> Android App (`com.aistudio.biuechat.vmwvcx`)** and download the updated `google-services.json`.
2. **Android 8+ Unknown Sources:** If sideloading `app-debug.apk` directly on a phone, enable **Install unknown apps** for your file manager/browser.
3. **Runtime Permissions:** Grant **Camera** and **Microphone** when starting a 3D Video Call or Voice Note, and **Notifications** on Android 13+ when enabling alerts in Settings.
4. **Release App Check:** Ensure your release keystore is linked with your `recaptcha_site_key` in Firebase Console -> App Check if distributing a Release APK.
