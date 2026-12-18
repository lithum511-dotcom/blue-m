# Firebase Setup Guide — Biue Chat (Native Android)

This project is a **native Android (Kotlin + Jetpack Compose + Gradle)** application — not a Capacitor/Vite web wrapper — and Firebase is already provisioned and wired directly into the Android app.

## 1. Already Configured in This Project
- **Android Firebase Config**: `app/google-services.json` (Project ID: `gen-lang-client-0822470421`, Package: `com.aistudio.biuechat.qxvnkm`).
- **Firestore Named Database**: `app/src/main/res/values/firebase_applet_config.xml` (`firestore_database_id`: `ai-studio-android-biuechat-c069b582-341b-4b97-b65c-1f4657735353`).
- **Authentication**: Firebase Auth + Google Sign-In via Jetpack Credential Manager (`AuthScreen.kt`).
- **Realtime Data & Auto Bot**:
  - `BiueRepository.kt` wires real-time `snapshots()` listeners for `users`, `uid_directory`, `contacts`, `auth_logs`, `token_link_progress`, `token_transactions`, `conversations` (1-on-1 & up to 500-member groups), `channels`, and 24h `statuses`.
  - `AutoBotRepository.kt` uses Firebase AI Logic (`Firebase.ai`) with App Check (`AppCheckInit.kt`).
- **Security Rules**: `firestore.rules` is already written, tested (`firestore.test.js`), and deployed (`firebase.json`).

> Note: Because there is no React/Vite/Capacitor `src/` layer in this native Android repo, `src/lib/firebase.ts` and `VITE_FIREBASE_*` keys in `.env.example` are not used and are not needed for the APK build.

## 2. Optional Console Setup (If Enabling Extra Firebase Products)
If you want to enable products beyond the auto-provisioned Firestore, Google Sign-In, App Check, and AI Logic:

1. **Firebase Storage** (for cloud-hosted avatar/voice/wallpaper binaries):
   - Open the [Firebase Console](https://console.firebase.google.com/) -> project `gen-lang-client-0822470421` -> **Storage** -> **Get started**.
   - Deploy `/storage.rules` from the project root:
     ```bash
     firebase deploy --only storage
     ```
   - Add `implementation(libs.firebase.storage)` to `app/build.gradle.kts` when ready to upload media blobs instead of preset/local URIs.

2. **Server-Side Token Enforcement (Cloud Functions)**:
   - Currently, `BiueRepository.claimLinkReward` and `BiueRepository.sendGatedMessage` update `tokenBalance` atomically inside Firestore transactions so the app works immediately without Cloud Functions.
   - Once you deploy a Firebase Cloud Function (`claim_link_reward` / message deduction), remove `tokenBalance` from `affectedKeys().hasOnly(...)` in `firestore.rules` so clients can no longer modify `tokenBalance` directly, then run:
     ```bash
     firebase deploy --only functions,firestore:rules
     ```

3. **APK Build**:
   - `app/google-services.json` is already in `app/` (native Gradle layout; there is no `android/app/` Capacitor folder).
   - Build the APK directly with:
     ```bash
     ./gradlew assembleDebug
     ```
