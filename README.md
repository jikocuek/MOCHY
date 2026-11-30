# MOCHY MUSIC 2.0
Android (Kotlin, Compose, Material 3, MVVM) + backend Python. Tanpa API key.

## Penting
- `ytmusicapi` adalah library TIDAK RESMI yang mengambil data dari YouTube Music. Ini bukan API resmi,
  bisa bertentangan dengan Ketentuan Layanan YouTube, dan bisa rusak sewaktu-waktu.
  Gunakan untuk pribadi; jangan dipublikasikan ke Play Store tanpa meninjau ketentuannya.
- Pemutaran memakai IFrame resmi. Tidak ada ekstraksi URL stream.

## 1. Jalankan backend
Komputer (Python 3.10+):
    cd backend
    pip install -r requirements.txt
    python test_server.py
    python server.py
Cek: http://localhost:8080/trending
Konfigurasi lewat environment variable (lihat .env.example; file .env tidak dibaca otomatis).
Docker: docker build -t mochy backend && docker run -p 8080:8080 --env-file backend/.env.example mochy

Untuk online, deploy folder backend (Dockerfile) ke layanan hosting dengan HTTPS.
Rate limit dihitung per IP koneksi; di balik reverse proxy semua pengguna terhitung satu IP.
Backend tidak memakai autentikasi, jadi jangan sebarkan alamatnya.

## 2. Build APK
Android Studio: Open folder MOCHY. Proyek tidak menyertakan Gradle wrapper; pilih Gradle 8.11.1
(Settings > Build Tools > Gradle > Local installation) atau jalankan `gradle wrapper --gradle-version 8.11.1`.
Butuh JDK 17+ dan SDK 36.
    gradle assembleDebug
GitHub: unggah isi folder ke repository, buka Actions > Build MOCHY, unduh artifact MOCHY-apk.

Release: buat keystore
    keytool -genkeypair -v -keystore release.jks -alias mochy -keyalg RSA -keysize 2048 -validity 10000
Isi env KEYSTORE_FILE, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD (di GitHub: secret KEYSTORE_B64 hasil
`base64 -w0 release.jks`, plus tiga lainnya). Tanpa keystore, APK release tidak ditandatangani dan tidak bisa dipasang.

## 3. Hubungkan aplikasi
Settings > Alamat backend:
- Emulator: http://10.0.2.2:8080
- HP satu Wi-Fi (hanya APK debug): http://IP-KOMPUTER:8080
- APK release: wajib HTTPS
Alamat bawaan bisa diubah di gradle.properties (MOCHY_API_URL).

## Endpoint
/health, /search?q=&filter=songs|artists|albums, /songs/{id}, /albums/{id}, /artists/{id},
/playlists/{id}, /recommendations/{id}, /trending, /new-releases, /artists/popular, /lyrics?title=&artist=

## Belum ada / berbeda dari spesifikasi
- Background playback, notifikasi, lock screen, MediaSession, service, audio focus, Media3 ExoPlayer:
  tidak dibuat karena pemutaran memakai IFrame (hanya saat terlihat; dijeda saat aplikasi ditinggalkan).
- Pilihan Audio Quality: tidak tersedia di IFrame.
- Retrofit: diganti OkHttp saja.
- Playlist milik pengguna disimpan di HP; tidak ada sinkron akun. Endpoint /playlists tersedia di backend,
  belum ada layar pencarian playlist YouTube Music.
- Trending searches diganti "Populer di chart".
- Clean architecture berupa paket dalam satu modul app.
- Mini player berada di bawah area video, karena video harus tetap terlihat.
