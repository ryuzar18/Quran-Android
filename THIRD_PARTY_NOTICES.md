# Atribusi dan pemberitahuan data

## Teks Arab dan terjemahan Indonesia

Teks Arab dan terjemahan Indonesia pada `app/src/main/assets/quran_data.json` berasal dari snapshot `data/kemenag/quran.json` milik [risan/quran-json](https://github.com/risan/quran-json), commit `6523a9ad3b73bb7e8cb3a9cdf0ea774b8bab3123`. Hash SHA-256 snapshot Kemenag: `01788dff3f4eeae066238f54a2f5ad111a088dd526fdd49fdbb780570c5d10c1`. Metadata sumber quran-json menyebut data Mushaf Standar Indonesia berasal dari [Qur'an Kemenag](https://quran.kemenag.go.id/) melalui API ayat Kemenag.

Metadata sumber quran-json menjelaskan bahwa teks Mushaf Kemenag diterbitkan dengan dasar [PMA 44/2016](https://jdih.kemenag.go.id/regulation-download/penerbitan-pentashihan-dan-peredaran-mushaf-al-qur%27an), Pasal 8(1), dan hanya teks UTF-8 biasa yang dipakai—bukan font, tata letak mushaf, atau ornamen. Metadata itu **tidak menyebut lisensi terpisah yang jelas untuk terjemahan Indonesia**. Aplikasi memberi atribusi kepada Kemenag dan quran-json, tetapi tidak mengklaim terjemahan tersebut dicakup lisensi CC BY-SA transliterasi atau lisensi MIT kode. Sebelum distribusi publik, konfirmasikan ketentuan terjemahan kepada Lajnah Pentashihan Mushaf Al-Qur'an Kemenag.

String Arab dan terjemahan dipertahankan persis dari bidang sumbernya. Tanda catatan kaki yang sudah tertulis di string terjemahan, seperti `1)`, ikut tampil; penjelasan catatan kaki yang berada pada bidang terpisah tidak disertakan di layar baca.

## Metadata Surah/Juz dan URL audio

Metadata Surah/Juz serta URL audio per ayat tetap berasal dari snapshot `data/quran.json` dan `data/juz.json` milik [gadingnst/quran-api](https://github.com/gadingnst/quran-api), commit `65055c76806c6303e4d7eb946d07dca4ecf77873`. Dalam aplikasi ini, data tersebut **tidak** menjadi sumber teks Arab atau terjemahan. README upstream mengatribusikan metadata dan URL audio ke [api.alquran.cloud](https://alquran.cloud/api).

Repositori `gadingnst/quran-api` menggunakan lisensi MIT untuk perangkat lunak repositorinya. Lisensi MIT itu tidak otomatis menetapkan lisensi untuk konten, metadata, atau rekaman suara yang dirujuknya. Audio Mishary Rashid Alafasy tidak dibundel; aplikasi hanya melakukan streaming URL per ayat melalui internet. Ketentuan penyedia rekaman tetap berlaku.

## Transliterasi `id-skb`

Transliterasi Indonesia `id-skb` berasal dari edisi yang diterbitkan oleh [risan/quran-json](https://github.com/risan/quran-json), commit `6523a9ad3b73bb7e8cb3a9cdf0ea774b8bab3123`. Menurut metadata sumber proyek tersebut, transliterasi dibuat secara otomatis dari teks Arab Kemenag dengan aturan bacaan Hafs, belum ditelaah pembaca berkualifikasi, dan dilisensikan [Creative Commons Attribution-ShareAlike 4.0 International (CC BY-SA 4.0)](https://creativecommons.org/licenses/by-sa/4.0/). Transliterasi ini bukan transliterasi resmi Kemenag. Atribusi dan pemberitahuan lisensi tersebut berlaku untuk transliterasi yang disertakan.

## Pemeriksaan snapshot dan batasan

Snapshot berisi 114 Surah dan 6.236 ayat. Setiap nomor Surah/Ayat pada snapshot Kemenag dicocokkan dengan metadata aplikasi; semua 6.236 transliterasi juga dicocokkan dengan edisi `id-skb` quran-json. Permintaan langsung ke API ayat Kemenag menolak akses tanpa otorisasi (HTTP 403), sehingga pemeriksaan dilakukan terhadap snapshot quran-json yang versinya dan hash-nya dicatat di atas, bukan dengan meminta ulang endpoint untuk setiap ayat.

Teks dan terjemahan dibundel secara lokal dan tidak diminta ulang dari API saat membaca. Audio memerlukan internet. Proyek ini belum memperoleh atau menyatakan telah memperoleh tashih resmi. Untuk penggunaan atau rilis di Indonesia, rujuk [Lajnah Pentashihan Mushaf Al-Qur'an Kementerian Agama](https://quran.kemenag.go.id/) mengenai persyaratan tashih dan ketentuan konten yang berlaku.

## Font Amiri Quran

Teks Arab memakai font Amiri Quran (AmiriQuran-Regular) dari proyek Amiri
(https://github.com/aliftype/amiri), diperoleh dari repositori Google Fonts
(`ofl/amiriquran`). Font dilisensikan di bawah SIL Open Font License 1.1;
teks lisensi lengkap tersedia di https://openfontlicense.org. Font dibundel
di `app/src/main/res/font/amiri_quran.ttf`.

## Audio offline

Audio Mishary Rashid Alafasy tidak dibundel di APK. Atas pilihan pengguna,
aplikasi dapat mengunduh audio per Surah dari URL yang sama ke penyimpanan
internal perangkat untuk diputar offline. Ketentuan penyedia rekaman tetap
berlaku.

## Jadwal sholat dan qadha

Jadwal sholat dihitung offline di perangkat dengan metode Kemenag RI; rujukan:
Bimas Islam Kemenag (https://bimasislam.kemenag.go.id/jadwal-sholat). Penjelasan qadha
salat/puasa diringkas (parafrase) mengikuti mazhab Syafi'i dari Rumaysho, Bincang Muslimah,
Konsultasi Syariah, dan NU Online. Lokasi hanya dipakai di perangkat untuk hitung jadwal
dan kiblat; tidak dikirim ke mana pun.
