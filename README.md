# MOCHY

## Membuat APK (gratis, lewat GitHub)
1. Ekstrak ZIP. Buat repository baru di github.com.
2. Unggah ISI folder MOCHY ke repository. Pastikan `.github/workflows/apk.yml` ikut
   (folder berawalan titik sering tersembunyi). Jika tidak ikut: Add file > Create new file,
   ketik nama `.github/workflows/apk.yml`, lalu tempel isinya.
3. Buka tab Actions > Build APK > Run workflow.
4. Setelah centang hijau, unduh artifact MOCHY-apk, ekstrak, pasang app-debug.apk di HP
   (izinkan "Instal aplikasi tidak dikenal").

## Mengisi API key
1. console.cloud.google.com > buat project.
2. Aktifkan "YouTube Data API v3".
3. Credentials > Create credentials > API key. Batasi key hanya untuk YouTube Data API v3.
4. Di aplikasi, tekan tombol API Key dan tempel.

## Batasan
- Memakai API dan pemutar resmi YouTube, bukan backend internal YT Music.
- Tidak memutar di latar belakang atau saat layar mati, tidak ada unduh lagu.
- Iklan mengikuti pemutar YouTube. Pencarian dibatasi kuota harian API.
- Lirik dari LRCLIB: tidak semua lagu tersedia, dan hasil pencocokan bisa keliru.
- APK debug untuk pemakaian pribadi; belum siap untuk Play Store.
