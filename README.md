# Binar Authenticator 🔐

*Read this in other languages: [English](README.md) | [Bahasa Indonesia](README_id.md)*

> **🚧 Development Status: Active Development**  
> *This project is currently under active development. Features, UI, and database schemas are subject to change. Contributions and feedback are welcome!*

Binar is a sleek, privacy-focused, and fully offline TOTP authenticator for Android, built with Kotlin and Jetpack Compose. It generates the 6- or 8-digit sign-in codes used by two-step verification, with no account, no sync, and no internet permission.

## 💡 Why Binar?
Binar is a personal project with three goals:
- **Exploring Kotlin**: Building a complete app with Kotlin and Jetpack Compose, from a multi-module architecture and coroutines/Flow to Room and CameraX.
- **A personal, ad-free authenticator**: A 2FA app of my own, free of ads and tracking, without depending on third-party apps.
- **Learning cryptography**: Understanding how TOTP/HOTP, AES-GCM, the Android Keystore and PBKDF2 really work by implementing them, verified against the test vectors from their RFCs.

## ✨ Key Features
- **Standard codes**: RFC 6238 (TOTP) on top of RFC 4226 (HOTP) with HMAC-SHA1, SHA256 or SHA512; 6 or 8 digits; periods of 10–300 seconds (default 30).
- **Add by QR or by hand**: Scan `otpauth://totp/...` codes (CameraX + bundled ML Kit model) or type the details in, with per-field validation. Every error says what happened and how to fix it.
- **Groups & sorting**: Your own groups with filters, plus manual order (hold and drag), A–Z, most copied (counted on the device) or newest. Pinned accounts can stay on top.
- **Edit & safe delete**: Change the issuer, name, group or pin. Swipe a card for Pin and Delete; deleting needs a 1.5-second hold and can still be undone for 5 seconds.
- **One-tap copy**: Haptic feedback, the clip is marked *sensitive* and cleared automatically after 15, 30 or 60 seconds. Codes can be hidden until tapped.
- **Encrypted vault**: Every account is sealed with AES-256-GCM using a non-exportable Android Keystore key and stored in Room. No secret is ever written to disk in plain text.
- **App lock**: Optional BiometricPrompt lock (fingerprint, face or device PIN) with a timeout. Screenshots, recordings and the Recents thumbnail are blocked (`FLAG_SECURE`) by default.
- **Encrypted backups**: Password-based `.otpbak` files (PBKDF2-HMAC-SHA256, 600,000 iterations + AES-256-GCM) that keep your order, pins and groups. On import, duplicates can be skipped or kept.
- **Truly offline**: The manifest *removes* `INTERNET` and `ACCESS_NETWORK_STATE`, including any merged in from libraries.
- **Binar design**: Own light and dark palette, Geist and Geist Mono fonts, the *b-ring* logo, an animated splash while the vault decrypts, and a first-run welcome screen.

## 🛠️ Technology Stack
- **Language & UI**: [Kotlin](https://kotlinlang.org/) 2.2, [Jetpack Compose](https://developer.android.com/compose) (Material 3)
- **Dependency Injection**: [Hilt](https://dagger.dev/hilt/)
- **Local Database**: [Room](https://developer.android.com/training/data-storage/room) + [DataStore](https://developer.android.com/topic/libraries/architecture/datastore) for settings
- **Camera & QR**: [CameraX](https://developer.android.com/media/camera/camerax) + [ML Kit Barcode Scanning](https://developers.google.com/ml-kit/vision/barcode-scanning) (bundled model)
- **Security**: Android Keystore, [androidx.biometric](https://developer.android.com/jetpack/androidx/releases/biometric), `javax.crypto`
- **Navigation & Serialization**: [Navigation Compose](https://developer.android.com/develop/ui/compose/navigation), [kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization)
- **Build**: Gradle convention plugins in `build-logic/`, version catalog in `gradle/libs.versions.toml`
- **Architecture**: Multi-module, light MVI (unidirectional data flow)

## 🏗️ Architecture & Project Structure
```text
Binar-Authenticator/
├── app/                      # Application (Hilt), MainActivity, NavHost
│   ├── lock/                 # AppLockController (ProcessLifecycle), LockScreen
│   ├── onboarding/           # WelcomeScreen (first run)
│   └── splash/               # BinarSplash (animated while decrypting)
├── build-logic/convention/   # Gradle convention plugins (android lib/app, compose, feature, hilt, jvm)
├── core/
│   ├── model/                # Pure JVM domain: Account, AccountGroup, OtpSecret, Outcome<T,E>, errors, settings
│   ├── crypto/               # Totp (RFC 6238/4226), Base32, AndroidKeystoreCipher, PasswordBackupCipher
│   ├── database/             # Room v2 (accounts + groups), repositories, encrypted backups, DataStore settings
│   └── designsystem/         # Binar theme, Geist typography, BrandMark, icons, shared components, CountdownRing
└── feature/
    ├── authenticator/        # Code list, search, groups, sorting + drag-to-reorder, edit, delete + undo
    ├── scanner/              # QR camera, otpauth:// parser, manual entry + validator
    └── settings/             # App lock, security, theme, backup export/import pages
```
`feature:*` modules depend only on `core:*`, never on each other; navigation between features is wired in `:app` through callbacks. `core:model` is a pure JVM module, so no Android API can leak into the domain.

Each screen has an immutable `UiState`, `Intent`s from the UI and one-off `Effect`s (snackbars, navigation) through a `Channel`. Every failure is an `Outcome<T, E>` with a sealed error type, so the UI handles each case exhaustively with `when` and never needs `try/catch`.

## 🔍 Under the Hood
- **Encrypted rows**: Each account (issuer, name, secret, parameters) is encoded as binary rather than JSON, so the secret never becomes an immutable `String` on the heap, then sealed with AES-256-GCM. The row ID is the AAD, so ciphertext cannot be swapped between rows. Rows that fail to decrypt (for example after a Keystore reset) are counted and shown, never silently dropped ([VaultAccountRepository.kt](core/database/src/main/kotlin/dev/binar/core/database/repository/VaultAccountRepository.kt)).
- **Lock as a UI gate**: The Keystore key is deliberately *not* bound to user authentication; otherwise the vault would become unreadable whenever biometrics change. `allowBackup=false` and `data_extraction_rules` keep the database out of OS backups.
- **Schema migrations**: The Room schema is at version 2 (groups, manual order, copy counts, source). Every new column has a default, so `AutoMigration(1 → 2)` upgrades old installs without data loss. Schemas are exported to [core/database/schemas/](core/database/schemas/).
- **Cheap ticking**: The ViewModel memoises codes per (account, time step) and only emits when a code actually changes, about once every 30 seconds. The countdown ring reads a per-frame clock inside its `Canvas` draw lambda, so each frame only redraws, with no recomposition or layout ([CountdownRing.kt](core/designsystem/src/main/kotlin/dev/binar/core/designsystem/component/CountdownRing.kt)).
- **App lock timing**: `AppLockController` observes `ProcessLifecycleOwner` and uses `elapsedRealtime`, so changing the clock cannot bypass the timeout. Until the lock state is known, only a blank surface is shown, so codes never flash on screen ([AppLockController.kt](app/src/main/kotlin/dev/binar/authenticator/lock/AppLockController.kt)).
- **Backup format**: `.otpbak` files are laid out as below. The whole header is GCM associated data, so tampering with the iteration count, salt or version is detected. Iterations are capped at 1,000–5,000,000 and files at 5 MB on import, and older backups (310,000 iterations) still open. The `TOTPBAK` magic and the `totp-authenticator-backup` format name are kept so every existing backup keeps importing ([PasswordBackupCipher.kt](core/crypto/src/main/kotlin/dev/binar/core/crypto/PasswordBackupCipher.kt)).
  ```text
  "TOTPBAK" | version (1B) | PBKDF2 iterations (4B) | salt (16B) | IV (12B) | AES-256-GCM(JSON) + tag
  ```

## 🧪 Testing
```bash
./gradlew testDebugUnitTest
```
JVM unit tests cover every RFC 6238 Appendix B and RFC 4226 Appendix D test vector, time-step boundaries, Base32 (RFC 4648), the backup cipher (round-trip, wrong password, tampered header, truncated file), the binary and JSON codecs, the `otpauth://` parser and manual-entry validator, list building (pins, groups, every sort order, search, reordering), backup formatting helpers, and the app lock timing. `AndroidKeystoreCipher`, Room and the camera flow need a real device and are not covered by JVM tests.

## 📱 Platform
Android only (`dev.binar.authenticator`, minSdk 26, targetSdk 36), shared as an APK. The UI is in Bahasa Indonesia. HOTP (counter-based) accounts and Google Authenticator bulk exports (`otpauth-migration://`) are rejected with a clear message rather than half-supported.

## 🚀 Getting Started

Make sure you have JDK 17 and the Android SDK 36 installed (set `sdk.dir` in `local.properties`).

1. **Clone the repository**
   ```bash
   git clone https://github.com/VicoTriansyahNasril/Binar-Authenticator.git
   cd Binar-Authenticator
   ```
2. **Build a debug APK**
   ```bash
   ./gradlew assembleDebug   # applicationId dev.binar.authenticator.debug
   ```
3. **Install it on a connected device**
   ```bash
   ./gradlew installDebug
   ```

Debug builds allow screenshots so UI work can be captured; release builds always honour the screenshot-blocking setting.

### Release APK
```bash
./gradlew assembleRelease   # app/build/outputs/apk/release/
```
Release builds are minified with R8 and split per ABI (`armeabi-v7a`, `arm64-v8a`, `x86`, `x86_64`) plus a universal APK. They are signed with the keystore described in `keystore.properties` at the repo root:
```properties
storeFile=release.jks
storePassword=...
keyAlias=...
keyPassword=...
```
`keystore.properties` and every `*.jks` / `*.keystore` file are git-ignored, so keep a backup: updates must be signed with the same key. Without them the release APK is left unsigned.

### Fonts
Geist and Geist Mono are bundled in `core/designsystem` so the app stays fully offline. Their licence (SIL OFL) is in [core/designsystem/licenses/](core/designsystem/licenses/).

## 📝 License
This project is open-source. Feel free to fork and modify!
