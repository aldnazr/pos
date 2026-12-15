# Guest Login — Implementation Plan

## Goal

Tambahkan opsi **Continue as Guest** pada layar login TillCraft POS (Android/Kotlin Compose + Firebase), tanpa membuka akses tanpa akun sama sekali: guest tetap mendapat sesi Firebase nyata dan workspace datanya sendiri.

## Konteks saat ini (terverifikasi di kode)

- Satu-satunya jalur masuk adalah Google Sign-In via Credential Manager di `app/src/main/java/com/example/auth/AuthManager.kt:83-126`, dengan auto sign-in di `attemptAutoSignIn()` (`AuthManager.kt:35-81`; bila `currentUser != null` langsung sukses, baris 42).
- `MainActivity.kt:85-95` (`AppContent`): `currentUser == null` → `AuthScreen`; selain itu → `TillCraftPosShell(currentUserId = uid)` dengan `key(uid)`, sehingga ViewModel/Repository dibuat ulang hanya bila uid berubah.
- `AuthScreen.kt:164-208` hanya punya tombol Google (`google_sign_in_button`), state `isSigningIn`/`isCheckingAutoSignIn`, dan banner `errorMessage`.
- Semua data terikat uid: `users/{uid}/products` dan `users/{uid}/orders` (`TillCraftRepository.kt:39-323`; `requireUserId()` di baris 35-37 plus cek `uid == userId` di setiap write). `PosViewModel.init` (`PosViewModel.kt:135-142`) me-seed katalog+order contoh bila kosong.
- `firestore.rules:11-17`: `isOwner(userId)` = `request.auth != null && request.auth.uid == userId`. Rules **tidak membedakan provider**, jadi user anonymous sudah lolos tanpa perubahan rules. `isSignedIn()` hanya dipakai sebagai helper di file yang sama.
- Sign-out hanya ada di header `OrdersScreen.kt:129-141` (testTag `orders_sign_out_button`), diteruskan dari `MainActivity.kt:183,205` → `PosScreenSwitch` → `OrdersScreen`. `TillCraftPosShell` sudah membuat `CredentialManager` + `scope` sendiri (`MainActivity.kt:116-118`) dan punya akses `viewModel` untuk toast (`FloatingPillToast`, `MainActivity.kt:215-220`).
- Belum ada kode anonymous/guest sama sekali di repo. Test yang ada: `ExampleUnitTest`, `ExampleRobolectricTest`, `firestore.test.js` (rules unit test, `node:test`).

## Keputusan yang terkunci

1. **Guest = Firebase Anonymous Auth, full-access.** `signInAnonymously()` → uid asli → workspace penuh di Firestore (Register/Catalog/Orders/Sales, seed katalog seperti user Google baru). Bukan mode lokal/in-memory, bukan read-only.
2. **Upgrade guest → Google mempertahankan data lewat linking.** Bila user anonymous menekan Sign in with Google, pakai `linkWithCredential()` (uid tidak berubah, `users/{uid}/` tetap) — bukan `signInWithCredential()` yang mengganti uid.
3. **UI status guest hanya di header Orders.** Begitu guest masuk, `AuthScreen` tidak terjangkau lagi (`MainActivity.kt:86-95`), jadi header Orders menampilkan badge "Guest" + tombol upgrade; AuthScreen hanya menambah tombol guest.
4. **Sign-out guest wajib konfirmasi.** Dialog peringatan bahwa data hilang permanen (akun anonymous tidak bisa login ulang — berlaku juga untuk uninstall/clear-data). Jalur Google tetap sign-out langsung tanpa dialog (tidak ada regresi).
5. **Guest bersifat opt-in.** Tombol di AuthScreen saja; tidak ada auto `signInAnonymously()` saat app dibuka pertama kali. Persistensi antar-restart didapat gratis dari `attemptAutoSignIn()` baris 42 + `AuthStateListener` di `AppContent`.

## Prasyarat di luar kode (memblokir QA bila belum dilakukan)

- Firebase Console → Authentication → Sign-in method → **aktifkan provider Anonymous** (Google sudah aktif). Tanpa ini, `signInAnonymously()` dan `linkWithCredential()` melempar `auth/operation-not-allowed`.
- Tidak perlu deploy rules (tidak ada perubahan `firestore.rules`).

## Langkah implementasi (urut)

### 1. `auth/AuthManager.kt` — fungsi guest + cabang link

- Tambah `onGuestSignInClicked(scope, onAuthSuccess, onAuthError)` mengikuti pola `onGoogleSignInClicked` (baris 83-126) tanpa Credential Manager:
  `Firebase.auth.signInAnonymously().await()` di dalam `scope.launch`; `CancellationException` diteruskan, exception lain → `Log.e(TAG, "Guest sign-in failed", e)` + `onAuthError(e.localizedMessage ?: "Guest sign-in failed")`.
- Di blok sukses credential Google (baris 108-112), bercabang pada status akun saat ini:
  - `Firebase.auth.currentUser?.isAnonymous == true` → `currentUser.linkWithCredential(GoogleAuthProvider.getCredential(token, null)).await()`
  - selain itu → jalur sekarang `signInWithCredential(...).await()`
- Petakan kode error link berikut menjadi pesan jelas via `onAuthError` (jangan sign-out, jangan timpa sesi guest): `auth/credential-already-in-use`, `auth/email-already-in-use`, `auth/provider-already-linked`. Pembatalan picker tetap senyap lewat jalur `GetCredentialCancellationException` yang sudah ada (baris 116-118).
- `attemptAutoSignIn()` dan `signOut()` **tidak berubah**: baris 42 sudah mencakup sesi anonymous yang persisten, dan `signOut()` (baris 128-145) berlaku sama untuk anonymous.

### 2. `ui/AuthScreen.kt` — tombol guest

- Tambah tombol sekunder (outlined/`TextButton`) **di bawah** tombol Google (setelah baris 208), `testTag("guest_sign_in_button")`, teks dari string baru (langkah 5). Tombol Google tetap primary dan tidak berubah posisi/label.
- Pisahkan state loading: `isSigningIn` (Google) dan state baru `isGuestSigningIn`; spinner hanya pada tombol yang ditekan, kedua tombol `enabled = !isSigningIn && !isGuestSigningIn && !isCheckingAutoSignIn`.
- `onClick` guest memanggil `onGuestSignInClicked` dengan pola callback yang sama persis dengan tombol Google (baris 165-184): sukses → `onAuthSuccess()`, error → tampilkan di banner `errorMessage` yang sudah ada (baris 147-160).
- Sertakan catatan singkat di bawah tombol guest (atau perbarui `auth_sync_note`) bahwa data guest hanya terikat device ini sampai di-upgrade ke Google. Teks di `strings.xml`.

### 3. `MainActivity.kt` — plumbing status guest dan upgrade

- `AppContent` (baris 75-96): turunkan `isGuest = currentUser?.isAnonymous == true` dari state listener yang sudah ada, teruskan ke `TillCraftPosShell(currentUserId = uid, isGuest = isGuest, ...)`. `key(uid)` **tetap** — link tidak mengubah uid, jadi ViewModel/flow tidak dibuat ulang; pastikan shell me-recompose saat `isGuest` berbalik `true → false` setelah link (jangan cache `isAnonymous` di `remember`).
- Di `TillCraftPosShell` (yang sudah punya `credentialManager`/`scope`, baris 116-118), buat callback upgrade:
  `onGoogleSignInClicked(context, credentialManager, onAuthSuccess = { refresh state user di AppContent }, onAuthError = { viewModel.showToast(it) }, scope = scope)` — error upgrade masuk ke toast shell yang sudah ada, bukan banner AuthScreen (layar itu tidak terlihat oleh guest).
- `refresh` eksplisit dari AppContent wajib ada sebagai sabuk pengaman: jangan hanya mengandalkan `AuthStateListener` terpicu oleh `linkWithCredential`. Implementasi harus memverifikasi perilaku listener ini saat QA (langkah Validasi #3); bila tidak terpicu, panggil assignment ulang `currentUser = Firebase.auth.currentUser` dari callback sukses.
- Teruskan `isGuest` + `onUpgradeToGoogle` lewat `PosScreenSwitch` (tambah parameter, teruskan ke `OrdersScreen` di cabang `PosTab.ORDERS`, baris 256-263) untuk kedua layout expanded/compact (baris 183/205).

### 4. `ui/OrdersScreen.kt` — badge, upgrade, konfirmasi sign-out

- Signature: tambah `isGuest: Boolean` dan `onUpgradeToGoogle: () -> Unit` (sejajar `onSignOut` yang sudah ada, baris 76).
- Di header (baris 120-142): bila `isGuest`, tampilkan badge teks "Guest" di samping `shift_label`, dan tombol upgrade (teks dari string `sign_in_with_google` yang sudah ada, atau string baru khusus upgrade) dengan `testTag("guest_upgrade_button")`, `enabled = !isProcessing`, ditempatkan sebelum ikon sign-out. Bila bukan guest, header tampil persis seperti sekarang.
- Ikon sign-out: bila `isGuest` → buka `AlertDialog` konfirmasi (judul + isi peringatan data hilang permanen + tombol Batal/confirm dari string langka 5; confirm memanggil `onSignOut()` yang sudah ada); bila bukan guest → `onSignOut()` langsung seperti sekarang (baris 130).

### 5. `res/values/strings.xml` — string baru (Bahasa Inggris, konsisten dengan file yang ada)

Di blok `<!-- Auth -->` (baris 4-11), tambah:
- `continue_as_guest` ("Continue as guest")
- `guest_badge` ("Guest")
- `guest_data_note` (catatan AuthScreen: data guest terikat akun device ini; upgrade ke Google agar permanen)
- `guest_upgrade_title` / isi dialog sign-out guest: `guest_sign_out_title`, `guest_sign_out_body`, `guest_sign_out_confirm`
- Reuse yang sudah ada bila cukup: `sign_in_with_google` (baris 9), `action_cancel` (baris 75), `cd_sign_out` (baris 11).

### 6. `data/TillCraftRepository.kt` — satu baris teks saja

- Ubah pesan `requireUserId()` (baris 37) dari `"...signed in with Google..."` menjadi netral, mis. `"User must be signed in before accessing Firestore."`. **Tidak ada perubahan logika**: cek `uid == userId` dan semua jalur Repository/PosViewModel sudah bekerja untuk uid anonymous.
- `FirestoreErrorHandler.kt` tidak berubah (semua akses null-safe, baris 31-47; email null untuk guest aman).

### 7. `firestore.rules` + `firestore.test.js`

- **`firestore.rules`: tidak ada perubahan.** Sengaja tidak melonggarkan ke unauthenticated, dan tidak menambah pengecualian per-provider — `isOwner` berbasis uid sudah benar untuk guest maupun Google, dan isolasi antar-user tidak berubah.
- `firestore.test.js`: tambah satu test bahwa konteks terautentikasi sebagai owner anonymous (`authenticatedContext(uid, { firebase: { sign_in_provider: "anonymous" } })` bila versi `@firebase/rules-unit-testing` terpasang mendukung token options itu — verifikasi saat implementasi; bila tidak, gunakan `authenticatedContext(uid)` biasa dan catat bahwa rules memang tidak membedakan provider) dapat list/create produk di path-nya sendiri, dan tetap gagal di path user lain. Test unauthenticated yang sudah ada (baris 41-57) tetap harus gagal.

## File yang disentuh

| File | Perubahan |
|---|---|
| `app/src/main/java/com/example/auth/AuthManager.kt` | `onGuestSignInClicked` baru + cabang `linkWithCredential` |
| `app/src/main/java/com/example/ui/AuthScreen.kt` | Tombol guest + state loading terpisah |
| `app/src/main/java/com/example/MainActivity.kt` | Teruskan `isGuest`/upgrade, callback toast + refresh |
| `app/src/main/java/com/example/ui/OrdersScreen.kt` | Badge Guest, tombol upgrade, dialog konfirmasi sign-out guest |
| `app/src/main/res/values/strings.xml` | String baru blok Auth |
| `app/src/main/java/com/example/data/TillCraftRepository.kt` | Teks error baris 37 saja |
| `firestore.test.js` | Satu test owner-anonymous |

Tidak disentuh: `PosViewModel.kt`, `PosModels.kt`, `firestore.rules`, `FirestoreErrorHandler.kt`, gradle (SDK `firebase-auth` sudah terpasang, `app/build.gradle.kts:113`).

## Mode kegagalan & risiko

- **Anonymous provider belum aktif di Console** → `operation-not-allowed`; tombol guest menampilkan error di banner yang sama, tombol Google tetap berfungsi. Ini kegagalan konfigurasi, bukan bug kode — langkah prasyarat di atas.
- **Akun Google sudah terikat uid Firebase lain** saat link → `credential-already-in-use`/`email-already-in-use`: tampilkan sebagai error/toast, sesi guest dan datanya **tetap utuh** (jangan fallback ke `signInWithCredential`).
- **Kehilangan data guest yang disalahpahami**: sign-out, uninstall, dan clear app data menghapus akses selamanya. Mitigasinya adalah dialog konfirmasi (langkah 4) dan catatan di AuthScreen (langkah 2) — keduanya bagian dari scope, bukan nice-to-have.
- **Listener tidak terpicu setelah link**: badge bisa tertinggal "Guest" sampai restart bila hanya mengandalkan `AuthStateListener`. Mitigasi refresh eksplisit (langkah 3) dan wajib diverifikasi di Validasi #3.
- **Abuse/kuota**: siapa pun bisa membuat akun anonymous tak terbatas, tetapi tiap akun terisolasi ke `users/{uidBarunya}/` sendiri sehingga tidak ada kebocoran antar-user. App Check enforcement dan rate-limiting **di luar scope**.

## Di luar scope

Login email/password atau nomor HP; sinkronisasi guest lintas device; pemulihan akun anonymous; email linking selain Google; perubahan `firestore.rules` termasuk hardening khusus anonymous; iOS/Web.

## Validasi

1. **Build & unit test**: `gradlew.bat testDebugUnitTest assembleDebug` dari root repo.
2. **Rules test** (bila emulator tersedia): `firebase emulators:start --only firestore` (host/port 8085 sesuai `firebase.json`), lalu `node --test firestore.test.js`. Test baru owner-anonymous lolos, test unauthenticated tetap gagal.
3. **Manual di device/emulator dengan jaringan** (setelah prasyarat Console):
   - Fresh install → AuthScreen menampilkan kedua tombol. Tap guest → masuk shell, seed katalog/order muncul, Register checkout, Catalog tambah produk, Orders ubah status, dan Sales semuanya bekerja seperti user Google.
   - Kill dan buka ulang app → tetap di shell guest dengan data yang sama, tanpa prompt Google (jalur `AuthManager.kt:42`).
   - Header Orders menampilkan badge Guest + tombol upgrade. Tap upgrade → picker Google → sukses → badge hilang **dan katalog/order yang sama tetap ada** (uid tidak berubah, bukan workspace baru). Verifikasi poin refresh-posisi-link pada risiko di atas.
   - Sign-out sebagai guest sebelum upgrade: dialog muncul; Batal tidak mengubah sesi; Konfirmasi → kembali ke AuthScreen. Tap guest lagi → uid baru, seed segar (data guest lama tidak terjangkau).
   - **Regresi Google**: user Google tidak melihat badge/tombol upgrade, sign-out langsung tanpa dialog, auto sign-in tetap bekerja.
   - Matikan jaringan atau nonaktifkan provider Anonymous di project uji → error tampil di banner AuthScreen, tombol Google tetap bisa dipakai; upgrade dengan akun Google yang sudah terikat uid lain → error/toast jelas, sesi guest tidak berubah.

## Kriteria penerimaan

- Pengguna tanpa akun Google bisa masuk lewat **Continue as guest**, memakai semua tab POS, dan datanya persisten di device itu setelah app ditutup/dibuka lagi.
- Guest bisa upgrade ke Google dari dalam app dan seluruh data guest-nya tetap ada setelah upgrade.
- Tidak ada jalur guest yang mengakses data uid lain, tidak ada akses unauthenticated ke Firestore, dan jalur Google Sign-In/auto-sign-in/sign-out lama tidak berubah perilakunya.
