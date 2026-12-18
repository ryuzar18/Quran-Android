# Al Quran Indonesia

Aplikasi Android untuk membaca Al-Qur'an — teks Arab, terjemahan Indonesia, dan transliterasi — dengan kendali utama di ponsel dan tampilan bacaan bersih pada layar eksternal yang mendukung Android `DisplayManager` presentation. Aplikasi ini tidak memakai Google Cast atau mirroring layar. Ditujukan untuk pembaca yang ingin membaca mushaf di ponsel sendiri, dan untuk yang ingin menampilkan ayat di layar besar (misalnya TV) sambil mengendalikan bacaan dari ponsel.

Versi saat ini: **2.0.4** (versionCode 7), paket `com.ishar.quran`.

## Cara kerja

- **Beranda:** daftar Surah, Juz, dan Penanda. Ikon pencarian membuka halaman khusus untuk mencari nama/nomor Surah dan Juz, referensi ayat, penanda, serta kata dalam terjemahan Indonesia. Keyboard Android tetap mendukung dikte suara. Pencarian tidak peka huruf besar/kecil, spasi, tanda hubung, atau tanda baca ("al baqarah" menemukan Al-Baqarah); nama Arab dicari tanpa harakat. Hasil ayat menampilkan Surah, nomor ayat, dan kutipan terjemahan, lalu membuka ayat saat diketuk.
- **Pembaca ponsel:** layar menampilkan sisa ayat pada Surah aktif dalam daftar yang dapat digulir; ayat terdekat dengan bagian atas menjadi ayat aktif dan posisi terakhir disimpan. Tombol ikon Sebelumnya/Berikutnya berpindah satu ayat. Ukuran huruf Arab, transliterasi, dan terjemahan dapat diatur sendiri-sendiri; preferensi ini hanya berlaku di ponsel. Terjemahan ponsel tampil secara default dan dapat disembunyikan.
- **Penanda:** di ponsel, tekan lama kartu ayat untuk langsung membuka konfirmasi Simpan atau Hapus penanda; aksi aksesibilitas kartu membuka dialog yang sama. Penanda terlihat pada kartu ayat dan dapat dihapus dari tab Penanda.
- **Audio:** aplikasi mengalirkan audio per ayat lewat internet (qari default Mishary Rashid Alafasy; tersedia 6 qari). Audio tidak dibundel; dapat diunduh per Surah ke penyimpanan internal untuk offline, atau semua 114 Surah sekaligus dari Pengaturan (resume, batal, peringatan ukuran dan ruang kosong).
- **Layar eksternal (TV):** ketika ada layar eksternal yang sesuai, ayat aktif diikuti ayat-ayat berurutan yang masing-masing muat utuh hingga layar hampir penuh, termasuk saat melewati batas Surah; tidak ada judul Surah/Juz di bagian atas. Tombol tetap di ponsel. Ukuran Arab, transliterasi, dan terjemahan TV diatur terpisah dan disimpan sendiri. Terjemahan TV tetap tersembunyi secara default, tetapi dapat ditampilkan dari Pengaturan. Setiap kenaikan ukuran TV diuji terhadap ayat terpanjang Al-Baqarah 2:282 memakai ukuran layar eksternal yang terhubung. Pengujian selalu memasukkan terjemahan sekalipun toggle-nya mati. Ukuran yang sudah dipilih tidak dikecilkan otomatis; jika layar berbeda membuat kombinasi tidak muat, pengguna dapat menurunkannya manual.
- **Jadwal sholat dan qadha:** halaman Salah menghitung jadwal sholat metode Kemenag offline dari lokasi HP (cadangan pilih kota manual), hitung mundur, tanggal Hijriah, jadwal 7 hari, arah kiblat, pengingat adzan per waktu, koreksi menit, serta qadha salat dan qadha puasa dengan angka hutang yang dapat diatur sendiri. Jadwal dihitung offline di perangkat (metode Kemenag RI: Subuh -20°, Isya -18°, Asar Syafi'i, ihtiyat +2 menit, Terbit -2, Imsak = Subuh -10 menit). Rujukan jadwal: Bimas Islam Kemenag (https://bimasislam.kemenag.go.id/jadwal-sholat). Penjelasan qadha mengikuti mazhab Syafi'i, diringkas dari Rumaysho (https://rumaysho.com/18853-manhajus-salikin-qadha-shalat-yang-luput-01.html), Bincang Muslimah, Konsultasi Syariah, dan NU Online; teks lengkap sumber ada di halaman Salah.
- **Tampilan:** tema mushaf kertas (siang) dan tinta pekat (malam) dengan satu aksen hijau; baris datar, garis tipis, tanpa kartu gradasi. Ikon beranda dan launcher memakai lambang dari desain yang diberikan pengguna. Tombol navigasi dan aksi baca memakai ikon dengan nama aksesibilitas, sementara pencarian tetap mendukung keyboard/dikte suara yang tersedia di perangkat.

## Pembaruan terbaru

Lihat [`CHANGES.md`](CHANGES.md) untuk daftar perbaikan bug dan perombakan UI.

## Build

Gunakan JDK 17 atau lebih baru serta Android SDK dengan platform 36 dan build-tools 36.0.0.

```bash
./gradlew assembleDebug lintDebug
python3 tools/validate_snapshot.py
./gradlew testDebugUnitTest   # uji logika pencarian
```

APK debug dibuat di `app/build/outputs/apk/debug/app-debug.apk`.

## Lisensi

- **Kode aplikasi:** repositori ini **tidak menyertakan berkas lisensi open-source untuk kode aplikasi** (tidak ada berkas `LICENSE` di repositori). Kode aplikasi tidak dinyatakan berlisensi terbuka.
- **Teks Arab dan terjemahan Indonesia:** berasal dari snapshot `data/kemenag/quran.json` milik [risan/quran-json](https://github.com/risan/quran-json), commit `6523a9ad3b73bb7e8cb3a9cdf0ea774b8bab3123`. Metadata sumber quran-json menjelaskan bahwa teks Mushaf Kemenag diterbitkan dengan dasar [PMA 44/2016](https://jdih.kemenag.go.id/regulation-download/penerbitan-pentashihan-dan-peredaran-mushaf-al-qur%27an), Pasal 8(1), dan hanya teks UTF-8 biasa yang dipakai — bukan font, tata letak mushaf, atau ornamen. Metadata itu **tidak menyebut lisensi terpisah yang jelas untuk terjemahan Indonesia**. Aplikasi memberi atribusi kepada Kemenag dan quran-json, tetapi tidak mengklaim terjemahan tersebut dicakup lisensi CC BY-SA transliterasi atau lisensi MIT kode. **Sebelum distribusi publik, konfirmasikan ketentuan terjemahan kepada Lajnah Pentashihan Mushaf Al-Qur'an Kemenag.** Proyek ini belum memperoleh atau menyatakan telah memperoleh tashih resmi.
- **Transliterasi `id-skb`:** berasal dari edisi yang diterbitkan oleh [risan/quran-json](https://github.com/risan/quran-json), commit `6523a9ad3b73bb7e8cb3a9cdf0ea774b8bab3123`, dan dilisensikan [Creative Commons Attribution-ShareAlike 4.0 International (CC BY-SA 4.0)](https://creativecommons.org/licenses/by-sa/4.0/). Transliterasi ini dibuat otomatis dan belum ditelaah pembaca berkualifikasi; ia bukan transliterasi resmi Kemenag.
- **Metadata Surah/Juz dan URL audio:** berasal dari snapshot [gadingnst/quran-api](https://github.com/gadingnst/quran-api), commit `65055c76806c6303e4d7eb946d07dca4ecf77873`. Repositori `gadingnst/quran-api` menggunakan lisensi MIT untuk perangkat lunak repositorinya. Lisensi MIT itu tidak otomatis menetapkan lisensi untuk konten, metadata, atau rekaman suara yang dirujuknya. Ketentuan penyedia rekaman tetap berlaku.
- **Font Amiri Quran:** teks Arab memakai font Amiri Quran (AmiriQuran-Regular) dari proyek Amiri (https://github.com/aliftype/amiri), dilisensikan di bawah SIL Open Font License 1.1; teks lisensi lengkap tersedia di https://openfontlicense.org. Font dibundel di `app/src/main/res/font/amiri_quran.ttf`.

Rincian lengkap atribusi, commit, dan hash snapshot ada di [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).

## Konten

Repositori ini membundel konten berikut di dalam aplikasi:

- Teks Arab Al-Qur'an (114 Surah, 6.236 ayat) dan terjemahan Indonesia, dari snapshot Kemenag pada `quran-json`, tersimpan lokal di `app/src/main/assets/quran_data.json`. Keduanya tidak diminta ulang dari API saat membaca.
- Transliterasi Indonesia `id-skb` dari quran-json, tersimpan lokal bersama teks di atas. Transliterasi dibuat otomatis oleh quran-json dan belum ditelaah pembaca berkualifikasi; ia bukan transliterasi resmi Kemenag.
- Nama/metadata Surah-Juz dan URL audio per ayat dari snapshot `gadingnst/quran-api`.

Yang **tidak** dibundel: **tidak ada berkas audio di dalam repositori maupun APK**. Audio (Mishary Rashid Alafasy dan 5 qari lainnya) dialirkan lewat internet dari penyedia rekaman saat diputar, atau diunduh oleh pengguna ke penyimpanan internal perangkatnya sendiri untuk offline. Ketentuan penyedia rekaman tetap berlaku.

## Data dan batasan

Asset `app/src/main/assets/quran_data.json` adalah snapshot lokal sekali ambil. Teks Arab dan terjemahan mengikuti `quran-json/data/kemenag/quran.json`; nama/metadata Surah-Juz dan URL audio mengikuti `gadingnst/quran-api`. Aplikasi tidak mengambil teks/metadata berulang dari API saat membaca. Rincian commit, hash snapshot, atribusi, dan batas ketentuan lisensi tercantum di [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).

Tanda catatan kaki yang sudah tertulis di string terjemahan, seperti `1)`, ikut tampil; penjelasan catatan kaki yang berada pada bidang terpisah tidak disertakan di layar baca. Koneksi TV fisik dan Voice Access tidak dapat diuji dari lingkungan build ini.
