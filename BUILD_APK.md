# Building the Biue Chat Android APK

Biue Chat is a native Android application built with Kotlin, Jetpack Compose, CameraX, Firebase Authentication (Google Sign-In), Cloud Firestore, and Firebase AI Logic.

## Prerequisites
- **Android Studio** (Ladybug or newer) or **JDK 17+** with Android SDK Platform 37 installed.
- Firebase configuration (`app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml`) — already provisioned in this project.

## Permissions Included in `AndroidManifest.xml`
- `INTERNET` & `ACCESS_NETWORK_STATE` — Realtime Firestore messaging & Firebase AI Logic.
- `CAMERA` — Live 3D Video Call stage via CameraX (requested at runtime).
- `RECORD_AUDIO` — Voice notes & voice/video calls (requested at runtime).
- `VIBRATE` — Incoming call haptic ring pulse.
- `POST_NOTIFICATIONS` — Android 13+ local alerts (requested at runtime).
- Photo selection uses the zero-permission Android **Photo Picker**.

## Step-by-Step APK Build Commands

1. **Build Debug APK** from the project root:
   ```bash
   ./gradlew assembleDebug
   ```
   The installable APK will be generated at:
   `app/build/outputs/apk/debug/app-debug.apk`

2. **Build Release APK / App Bundle**:
   ```bash
   ./gradlew assembleRelease
   # or for Google Play (.aab):
   ./gradlew bundleRelease
   ```

3. **Install onto an Android device (with USB debugging enabled)**:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

4. **Verify Firestore Security Rules locally** (optional):
   ```bash
   FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
   ```
