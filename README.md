# TillCraft POS

Aplikasi **Point of Sale (POS)** Android yang minimalis untuk kasir handheld: register penjualan, manajemen katalog produk & stok, kategori dinamis, riwayat order/struk, ringkasan penjualan per shift, dan pengaturan terminal — tersinkron ke **Cloud Firestore** per pengguna.

Nama proyek Gradle: `TillCraft` · Nama aplikasi: `TillCraft` · `applicationId`: `com.aistudio.tillcraftpos.kqzmxw`

---

## Daftar Isi

- [Fitur](#fitur)
- [Teknologi & Versi](#teknologi--versi)
- [Prasyarat](#prasyarat)
- [Mulai Cepat](#mulai-cepat)
- [Build & Run](#build--run)
- [Setup Firebase](#setup-firebase)
- [Konfigurasi & Secrets](#konfigurasi--secrets)
- [Arsitektur](#arsitektur)
- [Struktur Direktori](#struktur-direktori)
- [Model Data & Skema Firestore](#model-data--skema-firestore)
- [Keamanan (Firestore Rules)](#keamanan-firestore-rules)
- [Data Awal (Seed)](#data-awal-seed)
- [Preferensi Terminal](#preferensi-terminal)
- [Desain](#desain)
- [Pengujian](#pengujian)
- [Troubleshooting](#troubleshooting)
- [Catatan & Limitasi](#catatan--limitasi)

---

## Fitur

### Autentikasi (`AuthScreen`, `AuthManager.kt`)

| Fitur                  | Keterangan                                                                                                                                         |
| ---------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------- |
| Sign in with Google    | Via Android Credential Manager + Google ID Token → Firebase Auth (`linkWithCredential` bila sedang guest, `signInWithCredential` bila belum login) |
| Continue as Guest      | Firebase Anonymous Auth — data katalog/order terikat UID anonymous tersebut                                                                        |
| Upgrade guest → Google | UID tidak berubah, jadi data guest tetap dipertahankan (`AuthManager.kt:128-130`)                                                                  |
| Auto sign-in           | Percobaan login otomatis dengan akun Google yang sudah terotorisasi (`attemptAutoSignIn`)                                                          |
| Sign out               | Membersihkan credential state + `Firebase.auth.signOut()`; guest diberi dialog peringatan bahwa data guest akan hilang                             |

### Register (`RegisterScreen.kt`) — tab utama

- Daftar produk dengan thumbnail (`ProductThumbnail` / Coil), tab kategori, pencarian nama/SKU.
- Keranjang: tambah/kurang kuantitas per produk, hapus semua (`Clear`).
- Ringkasan **Subtotal → Pajak (%) → Total** otomatis; pajak dari pengaturan terminal (default 8%).
- **Take payment**: pilih metode `Card`, `Cash`, atau `QR / Tap`, lalu `Complete sale`.
- Checkout bersifat atomik (batch Firestore): membuat dokumen order berstatus `Paid` **dan** mengurangi stok produk sekaligus. Nomor order berikutnya dibuat dari nomor tertinggi yang ada (format `#TC-<n>`).
- **Barcode Quick Scan**: dialog input SKU manual (`BarcodeQuickScanDialog`) — cocokkan SKU/nama, produk langsung masuk keranjang, bunyi _beep_ bila aktif di pengaturan (lihat [Catatan & Limitasi](#catatan--limitasi) soal kamera).

### Orders (`OrdersScreen.kt`)

- Daftar order (terbaru di atas), pencarian berdasarkan nomor order/metode pembayaran.
- Filter status: semua / `Paid` / `Open` / `Refunded`.
- Ketuk order → detail struk (total, ringkasan item, metode, waktu).
- Aksi: **Mark paid** (order `Open` → `Paid`), **Refund order** (`Open`/`Paid` → `Refunded`; `Refunded` bersifat terminal dan tidak bisa diubah lagi — ditegakkan juga oleh Firestore Rules).

### Catalog (`CatalogScreen.kt`)

- Daftar produk dengan indikator stok: `Out`, `<n> low`, `<n> left` (ambang _low-stock_ dapat diatur, default 5).
- Tab filter: `All`, per kategori, dan `Low`.
- Pencarian nama/SKU, tombol `New` untuk menambah produk (nama, SKU, kategori, harga $, stok, URL gambar opsional).
- Edit produk yang tersedia saat ini: **harga dan stok** (`updateProduct`).
- Indikator ringkasan “_n low or out_” dan tombol reset filter.

### Categories (`CategoryManagementScreen.kt`)

- CRUD kategori: tambah, ganti nama, hapus, atur urutan tampil (`sortOrder`).
- Toggle **Shown in POS** — kategori tersembunyi tidak muncul sebagai tab di Register & Catalog.
- Mengganti nama kategori akan memperbarui field `category` pada produk terkait secara batch (maks. 450 dokumen per batch).

### Sales (`SalesScreen.kt`)

- Ringkasan per periode: **Today**, **7 days**, **30 days**.
- Metrik: _Net sales_, jumlah _orders_, _average ticket_, _items sold_.
- **Payment mix**: persentase + nominal per `Card` / `Cash` / `QR / Tap`.
- **Top items**: produk terlaris beserta jumlah terjual & pendapatannya.
- Tombol **Close shift** (ekspor ringkasan shift — saat ini berupa toast konfirmasi; lihat limitasi).

### Settings (`SettingsScreen.kt`)

| Pengaturan          | Nilai/default                      | Batas                                   |
| ------------------- | ---------------------------------- | --------------------------------------- |
| Appearance          | System                             | `Light` / `Dark` / `System`             |
| Low-stock threshold | 5 unit                             | 1–100                                   |
| Tax rate            | 8.0%                               | 0.0–50.0%                               |
| Beep on scan        | Aktif                              | —                                       |
| Terminal ID         | `TC-01` (“TillCraft · Counter 01”) | Info saja                               |
| Receipt printer     | “Star mPOP · Bluetooth — Ready”    | Info saja (belum terhubung SDK printer) |

Semua preferensi disimpan lokal via **DataStore Preferences** (`tillcraft_terminal_prefs`) dan langsung diterapkan (tema, ambang low-stock, pajak checkout, beep).

### Lain-lain

- **Dark mode** mengikuti `ThemeMode` (terang/gelap/sistem).
- **Responsif**: layar lebar ≥ 600dp memakai _navigation rail_; layar kecil memakai _bottom navigation_. Konten dibatasi maks. 640dp agar mudah dibaca.
- Semua string UI berada di `res/values/strings.xml` (Bahasa Inggris, siap dilokalisasi).
- Harga selalu disimpan sebagai **integer cents** dan ditampilkan format USD (`formatCents`, `Locale.US`).

---

## Teknologi & Versi

Versi dikelola terpusat di `gradle/libs.versions.toml`.

| Komponen          | Versi / Keterangan                                                                                            |
| ----------------- | ------------------------------------------------------------------------------------------------------------- |
| Bahasa            | Kotlin 2.4.21, target JVM 11                                                                                  |
| Build             | Android Gradle Plugin 9.4.1, Gradle wrapper di `gradle/wrapper`                                               |
| SDK               | `compileSdk` 36 (minor API 1), `targetSdk` 36, `minSdk` 24 (Android 7.0)                                      |
| UI                | Jetpack Compose (BOM 2024.09.00) + Material 3, `activity-compose` 1.10.1                                      |
| Arsitektur        | Single-Activity, MVVM (`ViewModel` + `StateFlow`), tanpa Navigation Component (switch tab manual)             |
| Backend           | Firebase BOM 35.1.0 — Cloud Firestore + Firebase Auth (Google & Anonymous)                                    |
| Auth UI           | AndroidX Credentials 1.5.0 + Google ID 1.1.1 (Credential Manager)                                             |
| Penyimpanan lokal | DataStore Preferences 1.1.7                                                                                   |
| Gambar            | Coil Compose 2.7.0                                                                                            |
| Concurrency       | Kotlinx Coroutines 1.10.2                                                                                     |
| Font lokal        | Inter & JetBrains Mono (`res/font/`)                                                                          |
| Testing           | JUnit4, Robolectric 4.16.1, Espresso 3.7.0, Compose Test; aturan Firestore via `@firebase/rules-unit-testing` |

> Dependensi yang belum dipakai (CameraX, Room, Retrofit/OkHttp, AppCheck, Firebase AI) tersedia dalam keadaan _commented-out_ di `app/build.gradle.kts` dan versi katalognya tetap disiapkan agar mudah diaktifkan.

---

## Prasyarat

1. **JDK 11+** (disertakan bersama Android Studio; toolchain Foojay resolver terkonfigurasi di `settings.gradle.kts`).
2. **Android Studio** (Ladybug atau lebih baru disarankan) dengan **Android SDK Platform 36**.
3. **Firebase CLI** — hanya bila ingin deploy Rules / menjalankan emulator Firestore.
4. Akun Firebase dengan:
   - **Firestore Database** bernama `ai-studio-android-532df031-7a35-4fd1-a8fe-3cc06de18a8b` (lihat [Setup Firebase](#setup-firebase) bila memakai proyek sendiri),
   - **Authentication**: provider _Google_ dan _Anonymous_ aktif,
   - file **`google-services.json`** (lihat catatan di bawah).

---

## Mulai Cepat

```bash
git clone <url-repo> tillcraft
cd tillcraft
```

1. **Letakkan `google-services.json`** di folder `app/` (dari Firebase Console → _Project settings → Your apps → Android app_ dengan package `com.aistudio.tillcraftpos.kqzmxw`).

   > Build tetap dapat berjalan tanpa file ini: plugin Google Services diatur `WARN` (`app/build.gradle.kts:92`) dan `googleServices.missing.passthrough=true` (`gradle.properties:28`). Namun **Sign in with Google membutuhkan** string `default_web_client_id` yang hanya dihasilkan dari `google-services.json` — tanpa itu, tombol Google akan menampilkan error konfigurasi.

2. **(Opsional) Variabel `.env`** — salin `.env.example` menjadi `.env` bila ingin menyertakan secret tambahan. Plugin Secrets memuat `.env` (yang ada di `.gitignore`) dan mengabaikan `FIREBASE_APPCHECK_DEBUG_TOKEN`. Saat ini aplikasi belum memanggil Gemini API secara langsung, jadi langkah ini opsional.

3. **Signing release** — kredensial dibaca dari `key.properties` di root proyek (abaikan file ini dari git), atau override lewat environment variable yang lebih diutamakan:

   | Environment      | Fallback `key.properties` | Default bila keduanya kosong |
   | ---------------- | ------------------------- | ---------------------------- |
   | `KEYSTORE_PATH`  | `storeFile`               | `${rootDir}/keystore`        |
   | `STORE_PASSWORD` | `storePassword`           | —                            |
   | `KEY_ALIAS`      | `keyAlias`                | `upload`                     |
   | `KEY_PASSWORD`   | `keyPassword`             | —                            |

   Build **debug** memakai `debug.keystore` bawaan (`androiddebugkey` / `android`).

---

## Build & Run

Gunakan Gradle wrapper (di Windows: `gradlew.bat`):

```powershell
# Build debug & langsung pasang ke HP/emulator yang terhubung
.\gradlew.bat installDebug

# Build APK debug / release
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:assembleRelease

# Lint
.\gradlew.bat :app:lintDebug

# Unit test (JVM / Robolectric)
.\gradlew.bat :app:testDebugUnitTest

# Instrumented test di perangkat
.\gradlew.bat :app:connectedDebugAndroidTest
```

Output APK: `app/build/outputs/apk/debug/` dan `…/release/`.

> Di Android Studio cukup tekan **Run ▶** dengan konfigurasi `app`. Perlu emulator/device dengan **API 24+** dan koneksi internet (Firestore & Auth bersifat live).

---

## Setup Firebase

Aplikasi memakai **database Firestore non-default** (bernama/ganti sesuai proyek Anda) yang ID-nya disimpan di:

- `app/src/main/res/values/firebase_applet_config.xml` → `firestore_database_id`
- `firebase.json` → `firestore[].database`

Bila memakai proyek Firebase sendiri, ganti kedua nilai tersebut dengan ID database Anda, lalu:

1. Aktifkan **Authentication → Sign-in method**: _Google_ dan _Anonymous_.
2. Tambahkan **SHA-1 fingerprint** keystore debug (dan release) pada aplikasi Android di Firebase Console agar login Google berhasil.
3. Deploy Rules:

   ```bash
   firebase deploy --only firestore:rules
   ```

4. **Emulator lokal (opsional)** — `firebase.json` mengonfigurasi emulator Firestore di `127.0.0.1:8085` (UI nonaktif):

   ```bash
   firebase emulators:start --only firestore
   ```

   Skema koleksi juga didokumentasikan mesin-terbaca di `firebase-blueprint.json`.

---

## Konfigurasi & Secrets

| Berkas                                             | Fungsi                                                                        | Status di repo                                                               |
| -------------------------------------------------- | ----------------------------------------------------------------------------- | ---------------------------------------------------------------------------- |
| `app/google-services.json`                         | Identitas Firebase, `default_web_client_id` untuk Google Sign-In              | **Tidak ada** — unduh dari Firebase Console                                  |
| `key.properties` (root)                            | `storeFile`, `storePassword`, `keyAlias`, `keyPassword` untuk signing release | Lokal — **jangan commit** (sudah ada di repo saat ini, pertimbangkan rotasi) |
| `.env` / `.env.example`                            | Secret via Secrets Gradle Plugin (mis. `GEMINI_API_KEY`)                      | `.env` di-`.gitignore`; contoh berisi placeholder ter-_comment_              |
| `local.properties`                                 | Path Android SDK mesin lokal                                                  | Di-`.gitignore`                                                              |
| `debug.keystore`, `keystore.jks`, `key.properties` | Material signing                                                              | Ada di root proyek — perlakukan sebagai rahasia                              |

Perizinan aplikasi saat ini hanya `INTERNET` (`AndroidManifest.xml`).

---

## Arsitektur

Single-Activity Compose (`MainActivity.kt`) dengan pola **MVVM + Repository**:

```
MainActivity (AppContent)
 ├─ belum login ──────────────► AuthScreen
 └─ sudah login ──────────────► TillCraftPosShell
     ├─ PosViewModel  ── TillCraftRepository ──► Cloud Firestore (Flow snapshots)
     │                                │
     │                                └── TerminalPreferencesStore ──► DataStore
     ├─ RegisterScreen   (tab REGISTER)
     ├─ OrdersScreen     (tab ORDERS)
     ├─ CatalogScreen    (tab CATALOG) ──► CategoryManagementScreen (sub-layar)
     ├─ SalesScreen      (tab SALES)
     └─ SettingsScreen   (sub-layar)
```

Prinsip utama:

- **State reaktif**: `TillCraftRepository` mengekspos `Flow` snapshot Firestore; `PosViewModel` mengubahnya menjadi `StateFlow<UiState<T>>` (`Loading` / `Success` / `Error`) dan state UI lain (keranjang, metode pembayaran, toast, periode sales, flag _processing_).
- **Per-user scoping**: `PosViewModel` dibuat ulang (`key = currentUserId`) setiap pengguna berubah; repository menolak operasi bila UID login tidak sama dengan UID target (mencegah write lintas pengguna).
- **Transaksi batch** untuk operasi multi-dokumen: checkout (order + kurangi stok), rename kategori (kategori + produk terkait), dan _seeding_ awal.
- **Error handling terpusat**: `FirestoreErrorHandler.kt` memetakan `FirebaseFirestoreException` menjadi pesan yang ramah pengguna; kegagalan tampil sebagai toast/`UiState.Error`.
- **Tema dari DataStore**: `MainActivity` mengamati `preferencesFlow` **sebelum** shell POS dibuat, sehingga mode tema berlaku juga di layar login.
- Navigasi tab/sub-layar dikelola dengan `rememberSaveable` + `BackHandler` (sub-layar → kembali; tab non-Register → kembali ke Register) — tidak ada Navigation Component.

### Berkas inti

| Berkas                             | Tanggung jawab                                                                                                 |
| ---------------------------------- | -------------------------------------------------------------------------------------------------------------- |
| `MainActivity.kt`                  | Entry point, gate autentikasi, shell 4 tab + 2 sub-layar, toast global, rail/bottom-nav responsif              |
| `auth/AuthManager.kt`              | Google Sign-In (Credential Manager), guest anonymous, upgrade akun guest, auto sign-in, sign-out               |
| `data/TillCraftRepository.kt`      | Seluruh akses Firestore: observe/create/update/delete, checkout, seeding                                       |
| `data/PosModels.kt`                | Model `Product`, `Category`, `Order`, enum status/metode, `UiState`, `formatCents`                             |
| `data/TerminalPreferencesStore.kt` | Preferensi terminal (DataStore) + pemutar _beep_ scan                                                          |
| `data/FirestoreErrorHandler.kt`    | Pemetaan error Firestore → pesan pengguna                                                                      |
| `ui/PosViewModel.kt`               | State & logika UI: keranjang, checkout, CRUD, kalkulasi sales, preferensi                                      |
| `ui/*Screen.kt`                    | Layar Compose per fitur (Auth, Register, Orders, Catalog, Sales, Categories, Settings)                         |
| `ui/components/PosComponents.kt`   | Komponen bersama: search bar, tab underline, thumbnail, bottom navigation, navigation rail, toast, dialog scan |
| `ui/theme/`                        | `Color.kt`, `Theme.kt`, `Type.kt` — sistem desain TillCraft Minimalist                                         |

---

## Struktur Direktori

```
.
├── app/
│   ├── build.gradle.kts              # Konfigurasi modul app, signing, dependensi aktif
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/
│       │   │   ├── MainActivity.kt
│       │   │   ├── auth/AuthManager.kt
│       │   │   ├── data/
│       │   │   │   ├── PosModels.kt
│       │   │   │   ├── TillCraftRepository.kt
│       │   │   │   ├── TerminalPreferencesStore.kt
│       │   │   │   └── FirestoreErrorHandler.kt
│       │   │   └── ui/
│       │   │       ├── AuthScreen.kt  RegisterScreen.kt  OrdersScreen.kt
│       │   │       ├── CatalogScreen.kt  CategoryManagementScreen.kt
│       │   │       ├── SalesScreen.kt  SettingsScreen.kt  PosViewModel.kt
│       │   │       ├── components/PosComponents.kt
│       │   │       └── theme/{Color,Theme,Type}.kt
│       │   └── res/
│       │       ├── values/{strings,colors,themes,firebase_applet_config}.xml
│       │       ├── font/{inter,jetbrains_mono}.ttf
│       │       ├── xml/{backup_rules,data_extraction_rules}.xml
│       │       └── drawable/ mipmaps/
│       ├── test/                     # Unit test / Robolectric
│       └── androidTest/              # Instrumented test
├── design/                           # Mockup HTML per layar (referensi desain)
├── gradle/libs.versions.toml         # Katalog versi & dependensi
├── build.gradle.kts  settings.gradle.kts  gradle.properties
├── firebase.json  firebase-blueprint.json  firestore.rules  firestore.test.js
├── DESIGN.md                         # Design system TillCraft Minimalist
├── .env.example
└── metadata.json                     # Metadata aplikasi (AI Studio)
```

---

## Model Data & Skema Firestore

Semua data pemilik (`merchant`) diisolasi per UID:

```
users/{userId}/categories/{categoryId}
users/{userId}/products/{productId}
users/{userId}/orders/{orderId}
```

### `Category`

| Field                    | Tipe      | Keterangan                             |
| ------------------------ | --------- | -------------------------------------- |
| `userId`                 | string    | UID pemilik (1–128 char)               |
| `name`                   | string    | Nama tampil (1–40 char)                |
| `shownInPos`             | bool      | Muncul sebagai tab di Register/Catalog |
| `sortOrder`              | int       | Urutan tampil (0–10000)                |
| `createdAt`, `updatedAt` | timestamp | Server timestamp                       |

### `Product`

| Field                    | Tipe      | Keterangan                                             |
| ------------------------ | --------- | ------------------------------------------------------ |
| `userId`                 | string    | UID pemilik                                            |
| `sku`                    | string    | Kode SKU (1–40 char; disimpan uppercase)               |
| `name`                   | string    | Nama produk (1–80 char)                                |
| `category`               | string    | Label kategori (1–40 char, mengacu ke `Category.name`) |
| `priceCents`             | int       | Harga dalam sen (0–10.000.000)                         |
| `stock`                  | int       | Stok (0–1.000.000)                                     |
| `imageUrl`               | string?   | URL thumbnail opsional (maks. 1000 char)               |
| `createdAt`, `updatedAt` | timestamp | Server timestamp                                       |

### `Order`

| Field                    | Tipe      | Keterangan                                                           |
| ------------------------ | --------- | -------------------------------------------------------------------- |
| `userId`                 | string    | UID pemilik                                                          |
| `orderNumber`            | string    | Nomor manusiawi, mis. `#TC-1049` (maks. 30 char)                     |
| `status`                 | string    | `Paid` \| `Open` \| `Refunded`                                       |
| `paymentMethod`          | string    | `Card` \| `Cash` \| `QR / Tap`                                       |
| `itemsSummary`           | string    | Ringkasan item, mis. `Canvas Tote, Yuzu Tonic (x2)` (maks. 500 char) |
| `itemCount`              | int       | Total unit (≥1)                                                      |
| `totalCents`             | int       | Total termasuk pajak (sen)                                           |
| `timeLabel`              | string    | Label jam lokal, mis. `10:42 AM`                                     |
| `createdAt`, `updatedAt` | timestamp | Server timestamp                                                     |

Lihat `PosModels.kt` (model Kotlin) dan `firebase-blueprint.json` (skema JSON) untuk definisi kanoniknya.

---

## Keamanan (Firestore Rules)

`firestore.rules` menerapkan **default-deny** dan kontrol ketat:

- Semua path yang tidak cocok → `allow read, write: if false`.
- Koleksi hanya dapat dibaca/tulis oleh pemiliknya (`request.auth.uid == userId`), termasuk akun guest anonymous.
- Validasi skema per entitas: nama field persis (`hasAll`/`hasOnly`), batas panjang & rentang numerik, nilai enum status/metode pembayaran dibatasi.
- `createdAt` tidak boleh diubah; `userId` tidak boleh berpindah kepemilikan.
- Transisi status order dibatasi: `Open → Paid|Refunded` atau `Paid → Refunded`. `Refunded` terminal.
- Update produk hanya boleh mengubah subset field yang sah: detail katalog penuh **atau** stok saja (jalur checkout).
- ID dokumen wajib cocok pola `^[a-zA-Z0-9_\-]+$` (1–128 char).

Pengujian Rules tersedia di `firestore.test.js` (lihat [Pengujian](#pengujian)).

---

## Data Awal (Seed)

Saat pengguna pertama kali masuk dan koleksinya kosong, `TillCraftRepository.seedInitialCatalogAndOrdersIfEmpty()` mengisi data contoh secara batch — masing-masing koleksi hanya di-seed bila masih kosong:

- **4 kategori**: Apparel, Drinks, Accessories, Gift Cards (semua `shownInPos = true`).
- **6 produk** (`TC-ACC-008` Heavyweight Canvas Tote $28.00/stok 24, `TC-DRK-019` Sparkling Yuzu Tonic $4.50/stok 3, `TC-APP-042` Washed Indigo Cap $34.00/stok 12, `TC-DRK-005` Cold Brew Oat Latte $5.25/stok 0, `TC-GFT-001` Studio Gift Card ($50)/stok 40, `TC-APP-017` Merino Crewneck Tee $48.00/stok 2) — termasuk contoh status _low_ dan _out of stock_.
- **5 order** (`#TC-1044`–`#TC-1048`) dengan kombinasi status `Paid`/`Open`/`Refunded` dan ketiga metode pembayaran.

Keranjang awal pada `PosViewModel` juga berisi demo (`TC-ACC-008 ×1`, `TC-DRK-019 ×2`) agar alur checkout langsung bisa dicoba.

---

## Preferensi Terminal

Disimpan di DataStore `tillcraft_terminal_prefs` oleh `TerminalPreferencesStore`:

| Key                   | Model       | Default  | Batas                       |
| --------------------- | ----------- | -------- | --------------------------- |
| `theme_mode`          | `ThemeMode` | `SYSTEM` | `light` / `dark` / `system` |
| `low_stock_threshold` | Int         | 5        | 1–100                       |
| `tax_rate_percent`    | Double      | 8.0      | 0.0–50.0                    |
| `beep_on_scan`        | Boolean     | `true`   | —                           |

Preferensi bersifat **per-installasi perangkat** (tidak disinkron ke Firestore).

---

## Desain

Sistem desain lengkap ada di [`DESIGN.md`](DESIGN.md) (“TillCraft Minimalist”):

- Monokrom tenang: kanvas putih `#FFFFFF`, ink arang `#111111`, permukaan netral `#F4F4F5`; warna semantik hanya untuk dot status stok (`success #15803D`, `warning #B45309`, `error #B91C1C`). Mode gelap didefinisikan di `DESIGN.md` dan `ui/theme/Color.kt`.
- Tipografi: **Inter** untuk UI, **JetBrains Mono** untuk SKU/harga/jumlah (`tabular-nums`).
- Flat tanpa bayangan: hierarki lewat hairline divider 1px `outlineVariant`, bobot font, dan spacing grid 4/8px (margin halaman 20px).
- Sudut: 8px (tombol/field), 12px (modal), 16px (bottom sheet), penuh hanya untuk dot/toast.
- Mockup HTML per layar tersedia di folder `design/` (`checkout_register_minimalist/`, `product_catalog_minimalist/`, `orders_receipts_minimalist/`, `sales_shift_summary_minimalist/`, `category_management_minimalist/`, `settings_minimalist/`).

---

## Pengujian

```powershell
# Unit test JVM + Robolectric
.\gradlew.bat :app:testDebugUnitTest

# Instrumented test (perangkat/emulator API 24+)
.\gradlew.bat :app:connectedDebugAndroidTest
```

Test yang ada: `ExampleUnitTest`, `ExampleRobolectricTest` (`app/src/test/`), `ExampleInstrumentedTest` (`app/src/androidTest/`).

Pengujian Firestore Rules (`firestore.test.js`, berbasis Node test runner + `@firebase/rules-unit-testing`):

```bash
# 1) Jalankan emulator Firestore (port 8085 sesuai firebase.json)
firebase emulators:start --only firestore

# 2) Di terminal/project Node terpisah dengan @firebase/rules-unit-testing terpasang:
node --test firestore.test.js
```

> Repo ini belum menyertakan `package.json`; pasang `@firebase/rules-unit-testing` secara lokal untuk menjalankan tes Rules. Variabel `GCP_PROJECT` dan `FIRESTORE_EMULATOR_HOST` (default `127.0.0.1:8085`) dapat dioverride.

---

## Troubleshooting

| Gejala                                                                  | Penyebab & solusi                                                                                                                                                                                                                                        |
| ----------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| “Google Sign-In configuration missing: default_web_client_id not found” | `app/google-services.json` belum ada. Unduh dari Firebase Console untuk package `com.aistudio.tillcraftpos.kqzmxw`, lalu rebuild.                                                                                                                        |
| Login Google gagal padahal konfigurasi ada                              | SHA-1 fingerprint keystore debug/release belum didaftarkan di Firebase Console; atau provider Google belum diaktifkan di Authentication.                                                                                                                 |
| `PERMISSION_DENIED` dari Firestore                                      | Pastikan login sebagai pemilik data (UID pada path `users/{uid}/…` sama dengan UID login) dan Rules terbaru sudah ter-deploy (`firebase deploy --only firestore:rules`). Periksa juga batas validasi field di [bagian Rules](#keamanan-firestore-rules). |
| Data tidak muncul setelah pindah proyek Firebase                        | ID database di `firebase_applet_config.xml` **dan** `firebase.json` harus sama dengan database tujuan; Rules harus di-deploy ke database tersebut.                                                                                                       |
| Build release gagal signing                                             | Lengkapi `key.properties` atau env `KEYSTORE_PATH`/`STORE_PASSWORD`/`KEY_ALIAS`/`KEY_PASSWORD` (lihat [Mulai Cepat](#mulai-cepat)).                                                                                                                      |
| Emulator Firestore `port already in use`                                | Port 8085 dipakai proses lain — hentikan prosesnya atau ubah port di `firebase.json` sekaligus di `firestore.test.js` (`FIRESTORE_EMULATOR_HOST`).                                                                                                       |
| Scanner hanya menerima input manual                                     | Memang sejak desain: pemindaian kamera belum diimplementasikan (dependensi CameraX masih _commented-out_). Gunakan dialog _Barcode Quick Scan_ dan ketik SKU.                                                                                            |

---

## Catatan & Limitasi

- **Barcode scanner**: dialog input SKU manual (`PosComponents.kt:375`); belum ada integrasi kamera (CameraX tersedia sebagai dependensi non-aktif).
- **Printer**: aksi _Print receipt_ dan info printer “Star mPOP · Bluetooth” saat ini berupa toast/info UI — belum ada integrasi SDK printer sungguhan. Begitu pula **Close shift** yang menampilkan toast ekspor ringkasan.
- **Mata uang & lokal**: harga diformat USD (`$`, `Locale.US`) dan label waktu `hh:mm a` US; string UI masih satu bahasa (Inggris).
- **Offline**: tidak ada cache lokal khusus (Room non-aktif); Firestore menangani persistensi offline bawaannya, tetapi seluruh alur mengasumsikan login Firebase (termasuk mode guest).
- **Seed data** bersifat contoh/demo dan hanya dibuat bila koleksi pengguna kosong; hapus dokumennya di Firestore bila ingin mulai dari nol yang bersih (akan ter-seed ulang saat koleksi kosong).
- **Signing material** (`debug.keystore`, `keystore.jks`, `key.properties`) saat ini berada di root repo — pastikan tidak terekspos publik dan rotasikan untuk rilis produksi.
- Proyek ini berasal dari templat AI Studio (`namespace = "com.anydev.pos"` dipertahankan), termasuk `metadata.json`; pertimbangkan rename namespace/package sebelum rilis produksi.
