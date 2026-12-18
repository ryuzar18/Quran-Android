# Perubahan: perbaikan bug dan perombakan UI

## 2.0.3
- Header Surah berhias di pembaca: kartu berbingkai ganda (digambar dari kode)
  berisi nama Arab (Amiri), nama Latin, dan "Surah N · Juz M · X Ayat",
  rata tengah; di bawahnya baris Basmala. At-Taubah (Surah 9) tampil tanpa
  baris Basmala. Kartu ikut menggulir bersama daftar ayat.
- Bar kontrol pembaca baru, rata tengah dengan jarak 8 dp: ▶ · Refresh · ‹ · ›
  (▶ paling depan). Tombol Terjemahan dihapus dari bar; terjemahan selalu
  tampil. Saklar "Tampilkan terjemahan" (default ON) pindah ke Pengaturan.
- Tidak ada logo di header pembaca (logo beranda tidak diubah).
- Navigasi Surah/Juz kini SATU baris tipis di dalam header, mengikuti cara
  masuk: dari Surah atau Penanda -> "‹ 35. Fatir | 36. Ya-Sin | 37. As-Saffat ›";
  dari Juz -> "‹ Juz 21 | Juz 22 | Juz 23 ›". Tidak pernah tampil bersamaan.
  Ujung (Surah 1/114, Juz 1/30) kosong tanpa aksi. Mode disimpan sehingga
  kembali dari Pengaturan tidak mengubahnya.
- Audio Bismillah diputar dulu sebelum ayat 1 untuk Surah 2-114 kecuali 9
  (file audio per ayat tidak berisi Bismillah). Memakai file ayat global 1
  dari qari aktif (offline bila sudah terunduh, selain itu streaming). Tidak
  ditambahkan untuk Al-Fatihah, At-Taubah, saat mulai dari ayat tengah, atau
  saat lanjut otomatis dari Surah sebelumnya. Saat Bismillah diputar, baris
  Basmala di header berwarna aksen dan ayat 1 belum ditandai. Refresh pada
  ayat 1 memutar Bismillah + ayat 1. Unduh Semua Audio tidak berubah.
- Pengaturan kini halaman berdiri sendiri (SettingsActivity), termasuk Kelola
  Audio sebagai sub-halaman. Pembaca tetap hidup di bawahnya: posisi ayat,
  status audio, dan pemutaran tidak disentuh; Back kembali persis seperti
  semula. Gulir otomatis, lompat ke ayat, dan buka Salah dari Pengaturan
  dijalankan di pembaca saat Pengaturan ditutup.
- Pindah halaman lebih cepat: halaman beranda dan pembaca dibangun sekali dan
  dipakai ulang (hanya bagian dinamis yang diperbarui); adapter pembaca tetap
  hidup dan hanya berganti data saat ganti Surah; jadwal Salah dihitung sekali
  per tanggal + lokasi + koreksi; ukuran/jumlah audio offline dihitung di
  thread latar dan di-cache, dibatalkan hanya setelah unduh/hapus selesai.
- Versi 2.0.3 (versionCode 6). Teks Arab, terjemahan, dan transliterasi di
  quran_data.json tidak diubah.

## 2.0.2
- Penjelasan qadha di halaman Salah kini bisa dilipat (default tertutup);
  isi dan angka qadha tidak berubah.
- Tombol "Unduh Semua Audio" hilang saat semua 6.236 ayat qari aktif sudah
  terunduh, diganti label "Semua audio sudah terunduh"; muncul lagi bila ada
  yang dihapus. Berlaku di daftar Surah, Pengaturan, dan Kelola Audio.
- Garis pembaca mode malam lebih jelas: hairline/border malam #4A4232 menjadi
  #6B5F45 (rasio 1,67–1,92:1 menjadi 2,64–3,03:1 terhadap semua permukaan malam).
  Mode siang tidak diubah.
- Garis ganda di atas pembaca dihapus: hairline di atas bar kontrol hilang,
  tinggal satu di bawah bar kontrol.
- Navigasi Surah/Juz kembali di pembaca: baris kecil di bawah judul,
  "‹ Surah sebelumnya | Surah berikutnya ›" dan "‹ Juz sebelumnya |
  Juz berikutnya ›"; ketuk pindah ke awal Surah/Juz itu, posisi dan audio ikut.
  Ujung (Surah 1/114, Juz 1/30) nonaktif.
- Nomor ayat gaya mushaf: di akhir teks Arab tiap ayat ditambahkan nomor
  Arab-Indic dalam kurung hias, mis. ﴿١﴾; badge nomor di kepala kartu tetap.
- Tombol Pengaturan kini ada di bar atas beranda, sejajar ikon Salah dan cari.
- Kolom cari dikenali Voice Access: contentDescription pendek "Search", label
  terlihat "Cari" di atas kolom, hint pendek; input angka qadha diaudit sama.
- Enam qari: Mishary Rashid Alafasy (default), Abdul Basit Murattal,
  Mahmoud Khalil Al-Husary, Mohamed Siddiq Al-Minshawi, Abdul Rahman
  Al-Sudais, Maher Al-Muaiqly. Pilihan qari di Pengaturan, nama qari aktif
  tampil di pembaca. Streaming dan unduhan memakai qari aktif, unduhan
  offline per qari (folder terpisah per edition). Koreksi: kode edition
  Al-Sudais yang benar adalah "ar.abdurrahmaansudais", bukan "ar.sudais"
  (api.alquran.cloud mengembalikan 404 untuk ar.sudais); Abdul Basit dan
  Al-Sudais hanya tersedia 192 kbps, empat qari lain 128 kbps. Unduhan
  Alafasy lama (files/audio/&lt;surah&gt;/...) dianggap milik ar.alafasy:
  tetap dipakai, tidak dihapus, tidak diunduh ulang. Ganti qari tidak
  menghapus unduhan qari lain.
- Halaman Kelola Audio baru (dari Pengaturan): per qari (ayat terunduh,
  ukuran, unduh semua, hapus semua qari itu), per Surah (status
  belum/sebagian/lengkap, ukuran, unduh, hapus), total ukuran semua audio +
  ruang kosong, batal/lanjut unduhan, berkas .part dibersihkan, satu unduhan
  berjalan. Tanda offline/streaming jelas di daftar dan pembaca.

## 2.0.1
- Perbaiki pembaca kosong (kotak cokelat memenuhi layar): garis pemisah (hairline)
  di semua halaman dikunci tepat 1 dp; sebelumnya tinggi WRAP_CONTENT membuatnya
  membengkak memenuhi layar dan mendorong kontrol + ayat keluar.
- TV: bingkai mushaf garis ganda mengelilingi tampilan dan tiap ayat dalam
  kotaknya sendiri bergaris (ayat aktif hijau lebih tebal, tetangga garis tipis),
  ayat aktif tetap di tengah.

## 2.0.0
- Pembangunan ulang total: desain "mushaf kertas" + mode malam (Otomatis/Siang/Malam)
  di semua halaman dan dialog; ikon aplikasi dan logo tidak berubah, logo tidak bergeser
  dan warnanya tetap. Tombol ringkas ~40 dp visual dengan area sentuh 48 dp.
- Halaman Salah baru dari ikon bar atas: jadwal sholat metode Kemenag dihitung offline
  dari lokasi HP (izin lokasi; cadangan pilih kota manual), lokasi + tanggal Masehi/Hijriah,
  sholat berikutnya + hitung mundur, jadwal hari ini dan 7 hari, arah kiblat, pengingat
  adzan per waktu, koreksi menit di Pengaturan.
- Qadha salat (per sholat) dan qadha puasa (hari): penjelasan cara mengikuti mazhab
  Syafi'i dari sumber kredibel, angka hutang dapat diatur sendiri (input + -/+),
  tombol "Sudah qadha", total tersisa, tersimpan persisten.
- Unduh Semua Audio di Pengaturan dan di atas daftar Surah: 114 Surah/6.236 ayat,
  lewati yang utuh, kemajuan + persen, batal, peringatan ukuran/Wi-Fi/ruang kosong.
- Pembaca ramping: chip Surah sebelum/sesudah dan baris tombol kedua dihapus;
  lompat ke ayat, gulir otomatis, unduh Surah aktif pindah ke Pengaturan.
  Daftar Surah/Juz/Penanda datar seragam sejajar, tombol audio di dalam baris,
  nama Arab kolom tetap.
- TV diperbaiki dari layar kosong 1.1.0: ayat aktif di tengah ukuran jendela
  Presentation sebenarnya, ukuran otomatis dipertahankan dan dikecilkan bila
  melebihi jendela; mode malam mushaf.
- Penanda, posisi terakhir, preferensi, dan unduhan audio 1.1.0 terbawa
  (package, kunci tanda tangan, nama preferensi, dan path unduhan sama).

## 1.1.0
- Lag scroll ayat dan lag menu beranda diperbaiki (payload bind, cache penanda/drawable,
  debounce simpan posisi + refresh TV, daftar beranda RecyclerView).
- Logo beranda + ikon timer + ikon cari berubah warna mengikuti menu aktif
  (Surah emas, Juz coral, Penanda teal terang).
- Tombol Refresh memutar ulang audio ayat aktif; penguatan audio sampai +20 dB;
  sleep timer 15/30/45/60 menit dari ikon timer beranda dan Pengaturan.
- TV: ayat aktif persis di tengah layar dengan ayat lain di atas/bawah, ukuran teks
  otomatis sebesar mungkin (manual tetap ada, mengubahnya mematikan otomatis).
- Layar HP tetap menyala saat membaca (dapat dimatikan), lompat ke ayat, gulir
  otomatis dengan kecepatan diatur, salin/bagikan ayat dari tekan lama kartu.
- Font Arab Amiri Quran (OFL 1.1) dibundel untuk HP dan TV.
- Audio offline per Surah: unduh dari daftar Surah/layar baca, status dan batal,
  hapus per Surah atau semua di Pengaturan; pemutaran memakai berkas lokal bila ada.

## Pencarian, penanda, dan tampilan TV
- Ikon pencarian kini membuka halaman tersendiri. Pencarian terlipat/ternormalisasi mencakup kata di terjemahan Indonesia, Surah, Juz, nomor, referensi ayat, dan penanda; hasil ayat menunjukkan kutipan terjemahan dan membuka ayat terkait.
- Tekan lama kartu ayat atau gunakan aksi aksesibilitas untuk langsung membuka konfirmasi Simpan/Hapus penanda. Tombol bookmark di toolbar pembaca dihilangkan; penanda tetap tampak di kartu dan dapat dihapus dari tab Penanda.
- TV mulai dari ayat aktif lalu menambahkan ayat-ayat berikutnya dalam urutan mushaf, termasuk lintas Surah, hanya bila setiap kartu utuh muat di sisa tinggi. Ukuran pilihan tidak diperkecil dan teks tidak dipotong.
- Teks Arab, terjemahan, transliterasi, dan asset Quran tidak diubah. Uji tampilan pada TV fisik tetap tidak tersedia di lingkungan build.

## Pembaruan logo dan layar TV
- Logo beranda serta ikon launcher adaptif, bulat, dan monokrom kini memakai lambang dari desain yang diberikan pengguna. Tema aplikasi dan layar TV diselaraskan ke teal gelap, coral, dan emas.
- Layar eksternal kini hanya menampilkan ayat aktif, tanpa judul Surah/Juz di bagian atas. Penanda ayat aktif tetap kecil dan tidak mengandalkan warna saja.
- Ukuran Arab, transliterasi, dan terjemahan untuk TV memiliki preferensi tersendiri; pengaturan huruf ponsel tidak berubah. Terjemahan TV tetap tersembunyi secara default.
- Setiap kenaikan ukuran diuji memakai tata letak dan metrik layar eksternal yang terhubung terhadap Al-Baqarah 2:282, termasuk terjemahan saat toggle mati. Ukuran tersimpan tidak diperkecil otomatis; pengguna dapat mengecilkannya sendiri bila layar berubah dan kombinasi tidak lagi muat.
- Verifikasi: `assembleDebug`, `lintDebug`, `testDebugUnitTest`, dan `tools/validate_snapshot.py` berhasil. Empat unit test lulus; lint menyisakan lima peringatan yang sudah ada pada sumber awal. TV fisik tidak tersedia untuk uji tampilan langsung.

Teks Arab, terjemahan, transliterasi, dan sumbernya **tidak diubah**. Fitur beranda, tabs Surah/Juz/Penanda, audio Mishary, dan pembaca dari versi sebelumnya dipertahankan; perilaku TV dua-ayat dari versi terdahulu digantikan oleh satu ayat aktif.

## Bug yang diperbaiki pada versi sebelumnya
1. **Audio terus berjalan di latar setelah kembali ke daftar.** Audio kini berhenti saat membuka beranda.
2. **TV mencampur dua Surah.** Pada ayat terakhir sebuah Surah, TV menampilkan ayat pertama Surah berikutnya di bawah judul Surah lama. Perilaku lama sudah memastikan pasangan ayat selalu dalam Surah yang sama; tampilan terbaru kini hanya menunjukkan ayat aktif.
3. **Jendela TV bisa muncul kembali setelah aplikasi berhenti** (refresh tertunda 800 ms tidak dibatalkan).
4. **Ayat terakhir Surah tidak bisa menjadi ayat aktif lewat gulir.** Kini ujung daftar = ayat terakhir.
5. **Ayat yang dipilih untuk penanda bisa berada di luar daftar** setelah kembali dari Pengaturan; kini direset.
6. **Pembukaan Surah panjang lambat** (Al-Baqarah membuat ±286 kartu sekaligus). Pembaca kini memakai `RecyclerView`; hanya kartu yang terlihat dibuat.
7. **Startup memblokir UI** saat mem-parse JSON 4 MB. Kini dimuat di thread latar dengan layar memuat dan tombol "Coba lagi"; hasil di-cache per proses.
8. **Keyboard menutupi kolom pencarian** pada Android 15 (edge-to-edge). Inset IME kini ditangani.
9. **Pencarian kaku**: "al baqarah", "Al Fatihah", atau tanpa harakat tidak cocok. Kini dinormalisasi.
10. **Fokus audio**: audio kini meminta audio focus, berhenti saat ada panggilan/aplikasi lain, dan memakai `AudioAttributes`.
11. **Aksesibilitas**: kartu ayat sebelumnya memakai `contentDescription` yang menggantikan isi teks sehingga TalkBack tidak membacakan ayat. Kini teks dibacakan, status lewat state description, dan aksi kustom "Simpan atau hapus penanda ayat" membuka konfirmasi yang sama dengan long-press. Status audio memakai live region.
12. Validasi data: jumlah ayat tiap Surah dicocokkan dengan metadata saat memuat.
13. Ikon peluncur adaptif dan backup rules ditambahkan.

## UI dari versi sebelumnya
- Beranda: kartu "Lanjutkan membaca" dengan progres Surah; baris daftar dengan lencana nomor, nama Arab, ringkasan ayat/jenis wahyu; pencarian berbentuk pil; tab Surah/Juz/Penanda.
- Pembaca: bilah kontrol membulat, progres Surah, kartu ayat dengan lencana nomor, penanda terlihat, teks Arab rata kanan, garis pemisah, transliterasi miring.
- Pengaturan: kartu terkelompok, pratinjau langsung ukuran huruf, saklar terjemahan ponsel/TV, kecepatan audio dengan tombol −/+.
- Palet lama navy–emas–hijau kini diganti oleh teal gelap–coral–emas.

## Batasan tersisa
- Tampilan tidak dapat diuji langsung pada TV fisik di lingkungan ini. Batas ukuran dihitung pada runtime dari layar eksternal yang terhubung.
- Font Mushaf khusus (mis. Amiri Quran, lisensi OFL) belum dibundel; font sistem masih digunakan.
- Lisensi terjemahan Kemenag dan tashih tetap perlu dikonfirmasi sebelum distribusi publik.
