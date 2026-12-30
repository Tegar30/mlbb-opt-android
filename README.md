# MLBB Optimizer (Android App — Samsung A55 + Shizuku)

Aplikasi Android native (**Kotlin + Jetpack Compose + Shizuku SDK**) untuk mengoptimalkan **Mobile Legends (`com.mobile.legends`)** tanpa root dan tanpa ketik perintah terminal lagi.

## Fitur Utama
- **Preset 1-Tap:** `Adem (0.80)`, `Seimbang (0.85)`, `Tajam (0.90)` + `120 FPS`.
- **Slider Custom:** atur downscale (`0.60`–`0.90` atau `disable`) & FPS (`60`, `90`, `120`, `Uncapped`).
- **Terapkan & Buka MLBB:** 1 tombol langsung menerapkan `cmd game set` lalu membuka MLBB.
- **Restore Normal:** kembalikan ke `standard` mode.
- **Floating Thermal Overlay:** widget melayang kecil (`suhu °C | baterai %`) di atas game (ketuk 2x untuk menutup).
- **RAM Monitor:** scan top 20 pemakan RAM (`dumpsys meminfo`), tandai `[SYSTEM]` vs `[USER]`, dan hentikan paksa aplikasi `[USER]` dengan 1 tap.
- **Compile MLBB:** jalankan `cmd package compile -m speed-profile -f` sekali setelah update game.

---

## Cara Dapat File `.apk` Tanpa Install Android Studio (GitHub Actions)

1. Buat repository baru di GitHub, lalu upload seluruh isi folder `mlbb-opt-android` ke branch `main`.
2. Buka tab **Actions** di repository GitHub kamu → workflow **Build Debug APK** akan berjalan otomatis (atau klik **Run workflow**).
3. Setelah selesai (centang hijau), scroll ke bagian **Artifacts** di halaman workflow tersebut, download **`mlbb-optimizer-debug-apk`**, ekstrak ZIP-nya, lalu install `app-debug.apk` di Samsung A55.

---

## Cara Build Lokal (Jika Punya Android Studio)
1. Buka folder `mlbb-opt-android` di Android Studio.
2. Tunggu Gradle sync selesai, lalu pilih **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

---

## Cara Pakai Pertama Kali
1. Pastikan **Shizuku-Next** (atau Shizuku) sudah berstatus **Running**.
2. Buka **MLBB Optimizer**, lalu tekan tombol **Hubungkan** di pojok kanan atas dan pilih **Allow all the time** pada popup Shizuku.
3. (Opsional) Aktifkan switch **Floating Thermal Overlay** dan beri izin *Display over other apps* jika diminta.
4. Pilih preset (misalnya **Seimbang 0.85 + 120 FPS**), lalu tekan **TERAPKAN & BUKA MLBB**.
