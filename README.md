# Waktu Solat & Arah Kiblat

Waktu solat JAKIM ikut zon, azan apabila masuk waktu, rekod solat fardu dan arah kiblat.
Boleh digunakan dalam dua bentuk:

1. **Apps Android (APK)** — azan berbunyi tepat pada waktunya walaupun skrin dikunci atau apps ditutup.
2. **Apps skrin utama (pelayar)** — untuk iPhone atau telefon lain. Azan berbunyi bila apps sedang terbuka.

Bunyi azan sudah tersimpan dalam apps, jadi tak perlu muat naik fail setiap kali:
- `sounds/azan_subuh.mp3`: azan Subuh, diikuti doa selepas azan.
- `sounds/azan.mp3`: azan Zohor, Asar, Maghrib dan Isyak, diikuti doa selepas azan.
- `sounds/notifikasi.mp3`: bunyi biasa.

## Pasang apps Android

Pautan untuk dikongsi (keluar gambar ikon apps di WhatsApp):
https://just4gamez.github.io/WAKTU-SOLAT-MALAYSIA-/pasang/

1. Buka tab **Releases** repositori ini di telefon dan muat turun `waktu-solat.apk`
   (atau dari tab **Actions** > larian terkini > `waktu-solat-apk`).
2. Buka fail itu. Jika telefon bertanya, benarkan **Pasang apps tidak diketahui** untuk pelayar/Fail (sekali sahaja).
3. Buka apps **Waktu Solat**. Pilih zon di bawah halaman **Utama**, kemudian di halaman **Tetapan** buka **Alarm Azan**, tekan **Aktifkan Alarm Azan** dan benarkan notifikasi.
4. Tekan **Uji Alarm (10 saat)** dan kunci skrin untuk dengar bunyinya.
5. Pilih bunyi untuk setiap waktu: **Azan**, **Bunyi biasa** atau **Senyap**. Tekan ikon di sebelah waktu dalam halaman **Jadual** (kubah masjid = azan, loceng = bunyi biasa, loceng berpalang = senyap), atau buka **Bunyi Azan Setiap Waktu** dalam **Tetapan**.

Halaman dalam apps:
- **Utama:** waktu seterusnya dan pilihan zon di bawah.
- **Jadual:** waktu solat hari ini dengan ikon bunyi setiap waktu, dan ringkasan solat hari ini di bawah.
- **Rekod:** tanda solat yang sudah dibuat, lihat yang tertinggal hari ini dan 7 hari lepas, tekan ✗ untuk tukar kepada ✓ selepas qada.
- **Kiblat:** kompas yang ikut arah telefon. Letak telefon mendatar dan pusing sehingga anak panah merah berada di bawah tanda di atas bulatan.
- **Tetapan:** senarai tetapan: zon, format masa 12 jam, bunyi setiap waktu, kuat bunyi azan, alarm azan, bunyi walaupun mod senyap, uji bunyi, kemas kini apps, panduan kompas dan cara pasang.

Nota:
- Buka apps sekurang-kurangnya sebulan sekali supaya jadual alarm diperbaharui (alarm dijadualkan 30 hari ke hadapan).
- **Bunyi Walaupun Mod Senyap** (Tetapan, apps Android sahaja, hidup secara asal): azan dan bunyi biasa dimainkan
  melalui bunyi penggera (alarm) telefon, jadi tetap berbunyi dalam mod senyap, getar dan Jangan Ganggu.
  Ia tidak berbunyi jika Jangan Ganggu ditetapkan untuk menyekat penggera (contohnya mod Senyap Sepenuhnya).
  Matikan suis ini jika mahu bunyi ikut mod senyap telefon.
- Apps mainkan azan sendiri sampai habis (notifikasi ada butang **Hentikan**). Ikon jam penggera kecil di bar atas
  menunjukkan alarm azan seterusnya sudah dipasang.
- **Kuat Bunyi Azan** (Tetapan): pilih 10% hingga 100%. Semasa azan, apps tetapkan kelantangan penggera telefon
  kepada tahap ini dan kembalikan seperti asal selepas itu. Tandakan **Ikut kelantangan penggera telefon** jika mahu
  guna kelantangan telefon sahaja.
- Sesetengah telefon (Xiaomi, Oppo, Vivo, Huawei, Samsung) menyekat apps di latar. Jika butang
  **Benarkan Berjalan di Latar** muncul dalam Alarm Azan, tekan dan pilih **Benarkan**. Jika alarm masih tidak berbunyi,
  buka Tetapan > Apps > Waktu Solat > Bateri dan pilih **Tiada sekatan**.
- **Kemas Kini Apps** (Tetapan): apps menyemak versi baru di GitHub bila dibuka (paling kerap setiap 3 jam), muat turun
  dan pasang sendiri. Kali pertama, telefon minta izin **Benarkan dari sumber ini** untuk apps Waktu Solat, dan Android
  biasanya masih minta tekan **Kemas kini** sebelum memasang. Versi apps sebelum ciri ini perlu dipasang secara manual sekali.

## Pasang apps skrin utama (iPhone / pelayar)

Buka halaman GitHub Pages repositori ini, kemudian:
- **iPhone (Safari):** butang Kongsi > **Tambah ke Skrin Utama**.
- **Android (Chrome):** menu ⋮ > **Pasang apps** / **Tambah ke skrin utama**.

## Untuk pembangun

```bash
npm ci
npm run build          # salin apps web ke www/
npm run android:sync   # sediakan projek Android + salin bunyi ke res/raw
cd android && ./gradlew assembleDebug
```

Jadual waktu diambil dari `api.waktusolat.app` (data JAKIM e-Solat) dan salinan sebulan disimpan dalam telefon.
Jika fail `sounds/azan.mp3` ditukar, naikkan nombor versi saluran dalam `ALARM_CHANNELS` (contoh `azan_penuh_v3`)
kerana Android tidak menukar bunyi saluran yang sudah dibuat.
