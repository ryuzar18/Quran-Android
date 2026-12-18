# Al Quran Indonesia

Aplikasi Android untuk membaca Al-Qur'an dengan kendali utama di ponsel dan tampilan bacaan bersih pada layar eksternal yang mendukung Android `DisplayManager` presentation. Aplikasi ini tidak memakai Google Cast atau mirroring layar.

## Yang tersedia

- Daftar Surah, Juz, dan Penanda; ikon pencarian membuka halaman khusus untuk mencari nama/nomor Surah dan Juz, referensi ayat, penanda, serta kata dalam terjemahan Indonesia. Keyboard Android tetap mendukung dikte suara.
- Teks Arab dan terjemahan Indonesia dari snapshot Kemenag pada `quran-json`; transliterasi Indonesia `id-skb` dari quran-json. Semuanya tersimpan lokal dan tidak diminta ulang dari API saat membaca.
- Nama/metadata Surah-Juz dan URL audio per ayat tetap memakai snapshot `gadingnst/quran-api`; aplikasi mengalirkan audio Mishary Rashid Alafasy lewat internet. Audio tidak dibundel; dapat diunduh per Surah ke penyimpanan internal untuk offline.
- Layar ponsel menampilkan sisa ayat pada Surah aktif dalam daftar yang dapat digulir; ayat terdekat dengan bagian atas menjadi ayat aktif dan posisi terakhir disimpan. Tombol ikon Sebelumnya/Berikutnya berpindah satu ayat.
- Ukuran huruf Arab, transliterasi, dan terjemahan pada bacaan ponsel dapat diatur sendiri-sendiri; preferensi ini hanya berlaku di ponsel. Terjemahan ponsel tampil secara default dan dapat disembunyikan.
- Ikon beranda dan launcher memakai lambang dari desain yang diberikan pengguna; tema aplikasi mushaf kertas (siang) dan tinta pekat (malam) dengan satu aksen hijau.
- Ketika ada layar eksternal yang sesuai, ayat aktif diikuti ayat-ayat berurutan yang masing-masing muat utuh hingga layar hampir penuh, termasuk saat melewati batas Surah; tidak ada judul Surah/Juz di bagian atas. Tombol tetap di ponsel. Ukuran Arab, transliterasi, dan terjemahan TV diatur terpisah dan disimpan sendiri. Terjemahan TV tetap tersembunyi secara default, tetapi dapat ditampilkan dari Pengaturan.
- Setiap kenaikan ukuran TV diuji terhadap ayat terpanjang Al-Baqarah 2:282 memakai ukuran layar eksternal yang terhubung. Pengujian selalu memasukkan terjemahan sekalipun toggle-nya mati. Ukuran yang sudah dipilih tidak dikecilkan otomatis; jika layar berbeda membuat kombinasi tidak muat, pengguna dapat menurunkannya manual.
- Di ponsel, tekan lama kartu ayat untuk langsung membuka konfirmasi Simpan atau Hapus penanda; aksi aksesibilitas kartu membuka dialog yang sama. Penanda terlihat pada kartu ayat dan dapat dihapus dari tab Penanda.
- Pencarian tidak peka huruf besar/kecil, spasi, tanda hubung, atau tanda baca ("al baqarah" menemukan Al-Baqarah); nama Arab dicari tanpa harakat. Hasil ayat menampilkan Surah, nomor ayat, dan kutipan terjemahan, lalu membuka ayat saat diketuk.
- Antarmuka mushaf kertas/malam: baris datar, garis tipis, tanpa kartu gradasi. Tombol navigasi dan aksi baca memakai ikon dengan nama aksesibilitas, sementara pencarian tetap mendukung keyboard/dikte suara yang tersedia di perangkat.

- Versi 2.0.0: pembangunan ulang total dengan desain "mushaf kertas" + mode malam di semua
  halaman (beranda, pembaca, pencarian, pengaturan, Salah, TV, dialog); ikon aplikasi tidak
  berubah. Halaman Salah: jadwal sholat metode Kemenag dihitung offline dari lokasi HP
  (cadangan pilih kota manual), hitung mundur, tanggal Hijriah, jadwal 7 hari, arah kiblat,
  pengingat adzan per waktu, koreksi menit, serta qadha salat dan qadha puasa dengan angka
  hutang yang dapat diatur sendiri. Tombol Unduh Semua Audio (114 Surah, resume, batal,
  peringatan ukuran dan ruang kosong). Pembaca ramping satu baris kontrol; lompat ke ayat,
  gulir otomatis, dan unduh Surah aktif pindah ke Pengaturan. TV diperbaiki: ayat aktif
  di tengah jendela Presentation sebenarnya, mode malam. Tombol ringkas (~40 dp visual,
  area sentuh 48 dp).
- Versi 1.1.0: tombol putar ulang audio, sleep timer, penguatan sampai +20 dB, ayat aktif
  di tengah TV dengan ukuran otomatis terbesar, layar tetap menyala saat membaca, lompat
  ke ayat, gulir otomatis, salin/bagikan ayat, font Amiri Quran, dan audio offline per Surah.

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

## Data dan batasan

Asset `app/src/main/assets/quran_data.json` adalah snapshot lokal sekali ambil. Teks Arab dan terjemahan mengikuti `quran-json/data/kemenag/quran.json`; nama/metadata Surah-Juz dan URL audio mengikuti `gadingnst/quran-api`. Aplikasi tidak mengambil teks/metadata berulang dari API saat membaca. Rincian commit, hash snapshot, atribusi, dan batas ketentuan lisensi tercantum di [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).

Transliterasi `id-skb` dibuat otomatis oleh quran-json dan belum ditelaah pembaca berkualifikasi; ia bukan transliterasi resmi Kemenag. Metadata lisensi quran-json tidak menyebut lisensi terpisah secara jelas untuk terjemahan Indonesia, sehingga ketentuan untuk distribusi publik perlu dikonfirmasi ke Kemenag. Koneksi TV fisik dan Voice Access tidak dapat diuji dari lingkungan build ini.

## Jadwal sholat dan qadha

Jadwal dihitung offline di perangkat (metode Kemenag RI: Subuh -20°, Isya -18°, Asar
Syafi'i, ihtiyat +2 menit, Terbit -2, Imsak = Subuh -10 menit) dari lokasi HP; kota manual
tersedia sebagai cadangan. Rujukan jadwal: Bimas Islam Kemenag
(https://bimasislam.kemenag.go.id/jadwal-sholat). Penjelasan qadha mengikuti mazhab
Syafi'i, diringkas dari Rumaysho (https://rumaysho.com/18853-manhajus-salikin-qadha-shalat-yang-luput-01.html),
Bincang Muslimah, Konsultasi Syariah, dan NU Online; teks lengkap sumber ada di halaman Salah.
