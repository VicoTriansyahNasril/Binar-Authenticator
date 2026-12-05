# Binar Authenticator

*Baca dalam bahasa lain: [English](README.md) | [Bahasa Indonesia](README_id.md)*

Aplikasi authenticator TOTP untuk Android, 100% offline, ditulis dengan Kotlin + Jetpack Compose.
Tanpa akun, tanpa sinkronisasi, tanpa izin internet.

## Latar belakang

Binar dibuat sebagai proyek pribadi dengan tiga tujuan:

- **Eksplorasi Kotlin.** Mencoba Kotlin dan Jetpack Compose pada aplikasi utuh, mulai dari arsitektur
  multi-modul, coroutine/Flow, Room, sampai CameraX.
- **Authenticator pribadi tanpa iklan.** Punya aplikasi 2FA sendiri yang bersih dari iklan dan
  pelacakan, dan tidak bergantung pada aplikasi pihak ketiga.
- **Belajar enkripsi.** Memahami langsung cara kerja TOTP/HOTP, AES-GCM, Android Keystore, dan
  PBKDF2 dengan mengimplementasikannya sendiri, lengkap dengan test vector dari RFC-nya.

## Fitur

**Kode**
- RFC 6238 (TOTP) di atas RFC 4226 (HOTP): HMAC-SHA1, SHA256, SHA512; 6 atau 8 digit; periode
  10–300 detik (default 30).
- Salin sekali ketuk dengan haptic; clip ditandai *sensitive* dan dihapus otomatis (15/30/60 detik).
- Opsi *Sembunyikan kode*: kode baru tampil setelah kartu diketuk.

**Menambah akun**
- Scan QR (`otpauth://totp/...`, CameraX + ML Kit, model bundled) dengan layar terpisah untuk kamera
  tidak ada, kamera gagal (bisa dicoba lagi) dan izin ditolak.
- Input manual dengan validasi per field; tiap kesalahan punya judul dan petunjuk perbaikan.

**Mengatur akun**
- Grup buatan sendiri (maks. 32 karakter), filter per grup, dan kelola/urutkan grup.
- Urutan: manual (tahan lalu seret kartu), nama A–Z, paling sering disalin (dihitung di perangkat),
  atau terbaru ditambahkan. Tampilan bisa dipisah per grup dan akun yang disematkan di atas.
- Layar edit: ubah issuer, nama, grup, dan pin. Detail token (algoritma, digit, periode) dan asal
  akun (QR, manual, backup) hanya ditampilkan.
- Geser kartu ke kiri untuk aksi *Sematkan* dan *Hapus*. Menghapus perlu *tahan 1,5 detik* di lembar
  konfirmasi, lalu masih ada 5 detik untuk *Urungkan*.

**Keamanan**
- Data akun dienkripsi AES-256-GCM dengan kunci Android Keystore lalu disimpan di Room. Tidak ada
  plaintext rahasia di disk.
- Kunci aplikasi opsional (BiometricPrompt: biometrik atau PIN perangkat) dengan timeout.
- `FLAG_SECURE` (blokir tangkapan layar, rekaman, dan thumbnail Recents) aktif secara default dan bisa
  dimatikan di Pengaturan. Build debug selalu mematikannya agar UI bisa di-screenshot.
- Manifest **menghapus** izin `INTERNET` dan `ACCESS_NETWORK_STATE`, termasuk yang ikut ter-merge dari
  dependensi.

**Cadangan**
- Ekspor/impor terenkripsi berbasis kata sandi (PBKDF2-HMAC-SHA256 600.000 iterasi + AES-256-GCM),
  file `binar-YYYY-MM-DD.otpbak`. Kata sandi minimal 12 karakter dengan indikator kekuatan.
- Cadangan menyimpan urutan manual, pin, dan nama grup. Saat impor, duplikat bisa dilewati atau
  disimpan keduanya.
- Pengaturan menampilkan kapan cadangan terakhir dibuat dan berapa akun di dalamnya.

**Tampilan**
- Identitas Binar: palet sendiri untuk terang/gelap, font Geist dan Geist Mono (OFL, dibundel di
  `core/designsystem`, lisensi di `core/designsystem/licenses/`), logo *b-cincin*.
- Tema: ikuti sistem, terang, atau gelap.
- Splash beranimasi saat vault didekripsi, layar *Welcome* pada pemakaian pertama (termasuk opsi
  pulihkan dari backup dan aktifkan kunci biometrik), serta lembar buka kunci.

## Build

Kebutuhan: JDK 17, Android SDK 36 (atur di `local.properties`). `minSdk` 26.

```bash
./gradlew assembleDebug          # APK debug (applicationId dev.binar.authenticator.debug)
./gradlew testDebugUnitTest      # seluruh unit test JVM
./gradlew assembleRelease        # R8 + resource shrinking, APK per ABI + universal
```

### Menandatangani build rilis

Build rilis membaca kredensial dari `keystore.properties` di root repo. File ini dan semua `*.jks` /
`*.keystore` diabaikan git, jadi jangan pernah di-commit. Tanpa file ini, `assembleRelease` tetap
jalan tetapi APK-nya tidak ditandatangani.

```properties
storeFile=release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

`storeFile` relatif terhadap root repo. Hasilnya ada di `app/build/outputs/apk/release/`: satu APK
untuk tiap ABI (`armeabi-v7a`, `arm64-v8a`, `x86`, `x86_64`) dan satu APK universal.

## Struktur modul

```
Binar-Authenticator/
├── app/                         Application (Hilt), MainActivity, NavHost
│   ├── lock/                    AppLockController (ProcessLifecycle), LockScreen
│   ├── onboarding/              WelcomeScreen (pemakaian pertama)
│   └── splash/                  BinarSplash (animasi saat dekripsi)
├── build-logic/convention/      Convention plugin Gradle (android lib/app, compose, feature, hilt, jvm)
├── core/
│   ├── model/        (JVM)      Domain murni: Account, AccountGroup, OtpSecret, OtpParameters,
│   │                            Outcome<T,E>, VaultError, BackupError, AppSettings
│   ├── crypto/                  Totp (RFC 6238/4226), Base32 (RFC 4648), AndroidKeystoreCipher,
│   │                            PasswordBackupCipher, DeviceAuthenticators
│   ├── database/                Room v2 (accounts + account_groups), VaultAccountRepository,
│   │                            GroupRepository, EncryptedBackupRepository, SettingsRepository (DataStore)
│   └── designsystem/            Tema Binar (palet, tipografi Geist), BrandMark, BinarIcons,
│                                komponen bersama (Buttons, Inputs, Surfaces, AccountAvatar),
│                                OtpCodeText (tnum), CountdownRing, rememberEpochTicker
└── feature/
    ├── authenticator/           Daftar kode, pencarian, grup, urutan + drag-to-reorder,
    │                            edit akun, hapus + undo, SecureClipboard
    ├── scanner/                 Kamera QR, OtpAuthUriParser, input manual + validator
    └── settings/                Kunci aplikasi, keamanan, tema, halaman ekspor/impor cadangan (SAF)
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
antar-baris. Baris yang tidak bisa didekripsi (misalnya Keystore direset) tidak dibuang diam-diam:
jumlahnya ditampilkan ke pengguna, dengan opsi menghapusnya.

Kolom plaintext hanya yang dibutuhkan untuk mengurutkan dan mengelompokkan, tanpa materi rahasia:
`is_pinned`, `created_at`, `group_id`, `position`, `copy_count`, dan `source`. Nama grup
(`account_groups`) juga plaintext karena hanya label lokal.

Kunci Keystore sengaja **tidak** diikat ke autentikasi pengguna. Kunci aplikasi adalah gerbang UI;
kalau kuncinya diikat, vault akan tidak terbaca setiap kali pengguna mengubah biometriknya.
`allowBackup=false` dan `data_extraction_rules` menjaga database keluar dari backup OS.

**Migrasi database.** Skema v2 menambah tabel grup dan kolom urutan, jumlah salin, dan sumber. Semua
kolom baru punya nilai default, jadi perpindahan dari v1 cukup lewat `AutoMigration(1 → 2)`. Baris
lama tetap berurutan lewat `created_at` sampai pertama kali disusun ulang. Skema diekspor ke
`core/database/schemas/`.

**Performa ticker.** Ada dua jam terpisah:

1. *ViewModel*: flow yang memancar tepat setelah tiap batas detik. Kode di-memo per (akun, langkah
   waktu), lalu `distinctUntilChanged` dan kesetaraan `StateFlow` memastikan UI hanya menerima state
   baru saat sebuah kode benar-benar berganti (sekitar sekali per 30 detik), bukan tiap detik.
2. *UI*: `rememberEpochTicker()` diperbarui per frame. Nilainya hanya dibaca di dalam lambda draw
   `Canvas` milik `CountdownRing`, jadi tiap frame hanya memicu redraw, tanpa recomposition atau
   layout. Satu-satunya yang recompose tiap detik adalah label angka detik di dalam ring (lewat
   `derivedStateOf`). Warna bergeser ke warna error di 5 detik terakhir, juga di dalam draw.

**Kunci aplikasi.** `AppLockController` mengamati `ProcessLifecycleOwner` dan memakai
`elapsedRealtime` (tidak terpengaruh perubahan jam). Aplikasi terkunci saat cold start dan setelah
berada di latar belakang melewati timeout. Selama status belum diketahui (`Pending`) yang tampil
hanya permukaan kosong, jadi kode tidak pernah sempat berkedip terlihat. Saat terkunci, layar
scanner/input manual dibuang dari back stack. Layar pengaturan dipertahankan agar ekspor/impor yang
sedang memakai file picker sistem tetap bisa selesai.

**Format cadangan** (`.otpbak`):

```
"TOTPBAK" | versi (1B) | iterasi PBKDF2 (4B) | salt (16B) | IV (12B) | AES-256-GCM(JSON) + tag
```

Magic `TOTPBAK` dan nama format `totp-authenticator-backup` di JSON sengaja tidak diubah, supaya
semua file cadangan yang pernah dibuat tetap bisa diimpor.

Seluruh header ikut sebagai AAD, sehingga perubahan iterasi, salt, atau versi terdeteksi sebagai
manipulasi. Iterasi default 600.000 (PBKDF2-HMAC-SHA256); karena jumlah iterasi tersimpan di header,
cadangan lama (310.000) tetap bisa dibuka. Saat impor, angkanya dibatasi (1.000–5.000.000) agar file
berbahaya tidak bisa membuat perangkat sibuk berlama-lama, dan ukuran file dibatasi 5 MB.

Isi JSON menyimpan akun dalam urutan manual, beserta pin dan nama grup (field `group` opsional, jadi
cadangan dari sebelum ada grup tetap valid). Saat impor, grup dicocokkan berdasarkan nama (tanpa
membedakan huruf besar/kecil) sehingga impor berulang tidak menggandakan grup. Entri yang tidak valid
dilewati dan dihitung; duplikat (secret + label sama) dilewati atau disimpan keduanya sesuai pilihan
pengguna.

## Pengujian

Unit test JVM (`./gradlew testDebugUnitTest`):

| Modul | Cakupan |
|---|---|
| `core:crypto` | Seluruh test vector RFC 6238 Appendix B (SHA1/256/512, 6 timestamp), RFC 4226 Appendix D, batas langkah waktu, waktu negatif; Base32 dengan vektor RFC 4648 dan error per posisi; cadangan: round-trip, kata sandi salah, header dimanipulasi, versi, file terpotong |
| `core:database` | Codec payload biner, codec JSON cadangan (termasuk grup) + validasi per entri |
| `core:designsystem` | Pengelompokan digit, teks untuk pembaca layar, hitung sisa waktu |
| `feature:authenticator` | Seksi pin dan grup, semua mode urutan, filter grup, pencarian, drag-to-reorder, kode mengikuti RFC dan cache berganti tepat di batas langkah |
| `feature:scanner` | Parser `otpauth://` (default, prioritas issuer, encoding, semua jalur error), validator input manual (termasuk kapan error mulai ditampilkan) |
| `feature:settings` | Kekuatan kata sandi, estimasi dan format ukuran file, nama file ekspor, format tanggal dan angka Indonesia, hitungan akun baru saat impor |
| `app` | AppLockController: cold start, timeout, kunci segera, perjalanan ke layar kredensial, mengaktifkan/mematikan kunci saat dipakai |

`AndroidKeystoreCipher`, Room, dan alur kamera butuh perangkat sungguhan, jadi tidak tercakup unit
test JVM.

## Batasan yang disengaja

- HOTP (berbasis penghitung) dan format ekspor massal Google Authenticator (`otpauth-migration://`)
  ditolak dengan pesan yang jelas, bukan diproses setengah jalan.
- Antarmuka hanya dalam bahasa Indonesia.
