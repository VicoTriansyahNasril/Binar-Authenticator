# TOTP Authenticator

Aplikasi authenticator TOTP untuk Android, 100% offline, ditulis dengan Kotlin + Jetpack Compose.

- RFC 6238 (TOTP) / RFC 4226 (HOTP): HMAC-SHA1, SHA256, SHA512; 6 atau 8 digit; periode 10–300 detik (default 30).
- Tambah akun lewat QR (`otpauth://totp/...`, CameraX + ML Kit, model bundled) atau input manual dengan validasi per field.
- Data akun dienkripsi AES-256-GCM dengan kunci Android Keystore lalu disimpan di Room. Tidak ada plaintext di disk.
- Kunci aplikasi opsional (BiometricPrompt: biometrik atau PIN perangkat), `FLAG_SECURE` di semua layar.
- Salin sekali ketuk dengan haptic; clip ditandai *sensitive* dan dihapus otomatis (15/30/60 detik).
- Ekspor/impor cadangan terenkripsi (PBKDF2-HMAC-SHA256 + AES-256-GCM) berbasis kata sandi.
- Manifest **menghapus** izin `INTERNET` dan `ACCESS_NETWORK_STATE`, termasuk yang ikut ter-merge dari dependensi.

## Build

Kebutuhan: JDK 17, Android SDK 36 (atur di `local.properties`).

```bash
./gradlew assembleDebug          # APK debug (applicationId dev.totp.authenticator.debug)
./gradlew testDebugUnitTest      # seluruh unit test JVM
./gradlew assembleRelease        # R8 + resource shrinking (belum ditandatangani)
```

## Struktur modul

```
totp-authenticator/
├── app/                         Application (Hilt), MainActivity, app lock, NavHost
│   └── lock/                    AppLockController (ProcessLifecycle), LockScreen
├── build-logic/convention/      Convention plugin Gradle (android lib/app, compose, feature, hilt, jvm)
├── core/
│   ├── model/        (JVM)      Domain murni: Account, OtpSecret, OtpParameters, Outcome<T,E>, VaultError, BackupError, AppSettings
│   ├── crypto/                  Totp (RFC 6238/4226), Base32 (RFC 4648), AndroidKeystoreCipher,
│   │                            PasswordBackupCipher, DeviceAuthenticators
│   ├── database/                Room (AccountEntity terenkripsi, AccountDao), VaultAccountRepository,
│   │                            EncryptedBackupRepository, SettingsRepository (DataStore), modul DI
│   └── designsystem/            TotpTheme (Dynamic Color + palet netral), OtpCodeText (tnum),
│                                CountdownRing, rememberEpochTicker
└── feature/
    ├── authenticator/           Daftar kode, pencarian, pin, swipe-hapus + undo, SecureClipboard
    ├── scanner/                 Kamera QR, OtpAuthUriParser, input manual + validator
    └── settings/                Kunci aplikasi, timeout, ekspor/impor cadangan (SAF)
```

Aturan dependensi: `feature:*` hanya bergantung ke `core:*`, tidak pernah ke feature lain. Navigasi
antar-feature dirangkai di `:app` lewat callback. `core:model` adalah modul JVM murni, jadi tidak ada
API Android yang bisa bocor ke domain.

## Keputusan arsitektur

**Alur data searah (MVI ringan).** Tiap layar punya `UiState` (sealed/data class immutable), `Intent`
dari UI, dan `Effect` sekali-jalan (snackbar, navigasi) lewat `Channel`. Semua kegagalan memakai
`Outcome<T, E>` dengan error bertipe sealed, sehingga UI memetakan setiap kasus secara exhaustive
dengan `when` tanpa `try/catch` di layer presentasi.

**Penyimpanan terenkripsi.** Isi tiap baris (issuer, nama, secret, parameter) di-encode biner
(bukan JSON, agar secret tidak menjadi `String` immutable di heap), lalu disegel AES-256-GCM dengan
kunci Keystore non-exportable. ID baris dipakai sebagai AAD, sehingga ciphertext tidak bisa ditukar
antar-baris. Kolom plaintext hanya `is_pinned` dan `created_at` untuk pengurutan. Baris yang tidak
bisa didekripsi (misalnya Keystore direset) tidak dibuang diam-diam: jumlahnya ditampilkan ke
pengguna, dengan opsi menghapusnya.

Kunci Keystore sengaja **tidak** diikat ke autentikasi pengguna. Kunci aplikasi adalah gerbang UI;
kalau kuncinya diikat, vault akan tidak terbaca setiap kali pengguna mengubah biometriknya.
`allowBackup=false` dan `data_extraction_rules` menjaga database keluar dari backup OS.

**Performa ticker.** Ada dua jam terpisah:

1. *ViewModel*: flow yang memancar tepat setelah tiap batas detik. Kode di-memo per (akun, langkah
   waktu), lalu `distinctUntilChanged` dan kesetaraan `StateFlow` memastikan UI hanya menerima state
   baru saat sebuah kode benar-benar berganti (sekitar sekali per 30 detik), bukan tiap detik.
2. *UI*: `rememberEpochTicker()` diperbarui per frame. Nilainya hanya dibaca di dalam lambda draw
   `Canvas` milik `CountdownRing`, jadi tiap frame hanya memicu redraw, tanpa recomposition atau
   layout. Satu-satunya yang recompose tiap detik adalah label angka detik di dalam ring (lewat
   `derivedStateOf`). Warna bergeser halus ke `colorScheme.error` di 5 detik terakhir, juga di
   dalam draw.

**Kunci aplikasi.** `AppLockController` mengamati `ProcessLifecycleOwner` dan memakai
`elapsedRealtime` (tidak terpengaruh perubahan jam). Aplikasi terkunci saat cold start dan setelah
berada di latar belakang melewati timeout. Selama status belum diketahui (`Pending`) yang tampil
hanya permukaan kosong, jadi kode tidak pernah sempat berkedip terlihat. Saat terkunci, layar
scanner/input manual dibuang dari back stack. Layar pengaturan dipertahankan agar ekspor/impor yang
sedang memakai file picker sistem tetap bisa selesai.

**Format cadangan** (`.totpbak`):

```
"TOTPBAK" | versi (1B) | iterasi PBKDF2 (4B) | salt (16B) | IV (12B) | AES-256-GCM(JSON) + tag
```

Seluruh header ikut sebagai AAD, sehingga perubahan iterasi, salt, atau versi terdeteksi sebagai
manipulasi. Iterasi default 310.000 (PBKDF2-HMAC-SHA256). Saat impor, angkanya dibatasi agar file
berbahaya tidak bisa membuat perangkat sibuk berlama-lama. Entri yang tidak valid dilewati dan
dihitung; duplikat (secret + label sama) dilewati.

## Pengujian

Unit test JVM (`./gradlew testDebugUnitTest`):

| Modul | Cakupan |
|---|---|
| `core:crypto` | Seluruh test vector RFC 6238 Appendix B (SHA1/256/512, 6 timestamp), RFC 4226 Appendix D, batas langkah waktu, waktu negatif; Base32 dengan vektor RFC 4648 dan error per posisi; cadangan: round-trip, kata sandi salah, header dimanipulasi, versi, file terpotong |
| `core:database` | Codec payload biner, codec JSON cadangan + validasi per entri |
| `core:designsystem` | Pengelompokan digit, teks untuk pembaca layar, hitung sisa waktu |
| `feature:authenticator` | Urutan pin/alfabet, pencarian, kode mengikuti RFC dan cache berganti tepat di batas langkah |
| `feature:scanner` | Parser `otpauth://` (default, prioritas issuer, encoding, semua jalur error), validator input manual |
| `app` | AppLockController: cold start, timeout, kunci segera, perjalanan ke layar kredensial |

`AndroidKeystoreCipher` dan alur kamera butuh perangkat sungguhan, jadi tidak tercakup unit test JVM.

## Batasan yang disengaja

- HOTP (berbasis penghitung) dan format ekspor massal Google Authenticator (`otpauth-migration://`)
  ditolak dengan pesan yang jelas, bukan diproses setengah jalan.
- Build release belum ditandatangani; tambahkan `signingConfig` sesuai keystore rilis Anda.
