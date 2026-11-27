# Rute Surakarta

Aplikasi desktop Java untuk membandingkan rute ambulans dan tur kurir UMKM di pusat Surakarta. Peta luring memuat 2.435 simpul jalan dan 4.786 busur berarah yang dibentuk dari cuplikan OpenStreetMap. Kepadatan lalu lintas, kejadian darurat dan pesanan merupakan skenario penelitian.

## Jalankan dalam satu langkah

Ekstrak ZIP. Pada komputer dengan **Java 17 atau lebih baru**, klik dua kali **Jalankan.bat** di Windows atau jalankan perintah berikut dari folder proyek.

```console
java -jar Rute-Surakarta.jar
```

JAR sudah berisi aplikasi dan peta. Program dapat dijalankan secara luring tanpa pemasangan pustaka tambahan. Untuk memeriksa versi Java, jalankan `java -version`. Kode dikompilasi dengan target Java 17 dan diuji pada Java HotSpot 27 di Windows.

![Mode kurir dengan urutan kunjungan dan perbandingan dua algoritma](Pratinjau.png)

## Dua percobaan pertama

1. **Ambulans.** Tampilan awal memperlihatkan perjalanan dari RS PKU Muhammadiyah ke area Pasar Gedhe Timur pada kondisi padat. Klik satu baris algoritma untuk melihat lintasannya. Ubah kepadatan menjadi **lancar**, lalu klik **Hitung dan bandingkan**. Jarak lintasan tercepat berubah dari 2,19 menjadi 2,61 km.
2. **Kurir UMKM.** Pilih jenis perjalanan **Kurir UMKM**, gunakan depot Pasar Triwindu dan enam pelanggan yang telah dicentang. Pada skenario padat, Held-Karp menghasilkan 39,19 menit dan Nearest Neighbor 44,58 menit. Pilih masing-masing baris untuk melihat urutan kunjungannya. Huruf D menandai depot. Nomor menunjukkan urutan layanan.
3. Gunakan roda tetikus atau tombol + dan − untuk memperbesar atau memperkecil peta. Tarik untuk menggeser dan klik **Pas peta** untuk melihat seluruh rute. Tombol **Ekspor GeoJSON** menyimpan garis untuk setiap algoritma serta titik layanan ke satu berkas yang dapat dibuka dengan QGIS.

## Gunakan melalui terminal

```console
java -jar Rute-Surakarta.jar lokasi
java -jar Rute-Surakarta.jar rute padat RS GEDE --peta rute.geojson
java -jar Rute-Surakarta.jar kurir padat TRI KLEWER BUKU GEDE CINDERA BANJAR KEMBANG --peta tur.geojson
java -jar Rute-Surakarta.jar eksperimen hasil-baru
```

Perintah `lokasi` menampilkan 14 kode lokasi beserta jarak pemetaan dari lokasi OSM ke jalan. Untuk kurir, kode pertama sesudah nama skenario adalah depot, diikuti pelanggan. Pilih skenario `lancar`, `sedang`, atau `padat`. Ekspor memakai urutan koordinat bujur, lintang.

## Bangun dan uji proyek

Dari folder yang sama, gunakan **JDK 17+** untuk menyusun ulang JAR atau menjalankan verifikasi.

```console
java Bangun.java
java Bangun.java uji
```

Perintah kedua membangun JAR dan menjalankan uji otomatis. Pengujian membandingkan pencarian A–B dengan Floyd-Warshall pada graf berarah yang memiliki titik terputus. Pengujian juga memeriksa konsistensi heuristik pada semua busur dan tujuan studi, menguji perubahan kepadatan, mencocokkan tur enam pelanggan dengan semua 720 permutasinya, serta menguji matriks asimetris lain hingga delapan pelanggan. Uji antarmuka mengubah mode, menghitung ulang, memilih baris pembanding, dan memeriksa pembatalan hasil saat parameter berubah.

## Desain eksperimen dan hasil

| Studi | Rancangan | Hasil utama |
| --- | --- | --- |
| Rute A–B | 12 tujuan dari area RS × 3 skenario. Dijkstra, A* dan Bellman-Ford memakai graf berbobot waktu yang sama | Ketiganya menghasilkan waktu perjalanan yang sama pada 36 kasus. Untuk RS ke Gedhe dalam kondisi padat, A* memeriksa 1.557 simpul dan Dijkstra 2.270 simpul. |
| Kurir | 5 susunan pelanggan × 4 ukuran (4, 6, 8, 10 pelanggan) × 3 skenario | Nearest Neighbor menyamai Held-Karp pada 10 dari 60 kasus. Median tambahan waktu perjalanan tercatat 8,31% dan maksimum 24,72%. |
| Biaya komputasi | 5 pemanasan, lalu 15 ulangan per metode dan kasus pada JVM yang sama. Urutan metode dirotasi | Pada 10 pelanggan, median waktu pembuatan matriks 3,44 ms. Median penyusunan urutan Held-Karp 97,90 µs dan Nearest Neighbor 0,50 µs pada mesin uji. |

**Cara membaca metrik.** Waktu tempuh mengukur jumlah bobot ruas, dalam detik pada CSV dan menit pada layar. Waktu komputasi diukur dengan `System.nanoTime()`. Jumlah simpul menunjukkan berapa simpul berbeda yang busur keluarnya diperiksa. Pemeriksaan busur menghitung tiap percobaan relaksasi, termasuk pengulangan Bellman-Ford. Untuk tur, selisih dihitung sebagai `100 × (waktu tur − waktu optimal) / waktu optimal`. Biaya membentuk matriks dihitung tersendiri satu kali per kasus. Pembacaan OSM, rekonstruksi geometri dan ekspor berada di luar pengukuran algoritma.

Antarmuka dan perintah rute tunggal memakai dua pemanasan dan lima pengukuran per metode agar interaksi tetap cepat. Untuk mereplikasi tabel laporan, gunakan perintah **eksperimen**. Waktu JVM dapat berubah antarproses dan perangkat. Pengukuran di bawah satu mikrodetik peka terhadap resolusi jam dan kompilasi JIT. Lima susunan pelanggan serta ukuran bertingkat dibekukan di `resources/data/kasus.tsv` agar dapat dibandingkan dengan studi sebelumnya. Himpunan pelanggan antarkasus bisa saling tumpang tindih.

## Dari OpenStreetMap ke graf

- **Cuplikan.** Snapshot 28 November 2026 pukul 00.50 WIB mencakup kotak dari 110,812° BT hingga 110,833° BT dan 7,576° LS hingga 7,559° LS. Java membaca OSM XML terkompresi secara langsung dengan StAX, memeriksa kelas jalan, arah satu arah dan bundaran, akses kendaraan serta hambatan fisik tertentu. Simpul menyimpan titik geometri OSM, termasuk titik lengkung. Graf dipotong ke wilayah studi dan komponen berarah yang dapat pergi dari dan kembali ke depot acuan Triwindu. [Permintaan data OSM](https://api.openstreetmap.org/api/0.6/map?bbox=110.812,-7.576,110.833,-7.559)
- **Lokasi.** Koordinat penanda titik diambil langsung dari OSM. Untuk penanda area, digunakan rata-rata titik batas unik. Lokasi dipetakan ke simpul jalan terdekat. Jarak pemetaan pada studi ini berkisar 12,51–133,98 m.
- **Bobot waktu.** Panjang ruas dihitung dengan Haversine. Kecepatan dasar 12–38 km/jam bergantung pada kelas jalan dan dibatasi oleh tag kecepatan numerik OSM jika tersedia. Durasi (detik) = 3,6 × panjang (meter) / kecepatan dasar (km/jam) × faktor kelas × faktor pasar. Pengali area pasar diterapkan satu kali jika titik tengah ruas berjarak maksimal 350 m dari Triwindu, Gedhe Timur atau Legi.
- **A–B.** Dijkstra memakai antrean prioritas. A* memakai jarak langsung ke tujuan dibagi kecepatan efektif maksimum dalam graf, sehingga estimasinya konsisten dan hasilnya optimal. Bellman-Ford memindai busur hingga nilai stabil atau mencapai batas |V|−1 putaran.
- **Tur.** Setiap titik menjalankan Dijkstra untuk membentuk matriks waktu berarah. Held-Karp menghitung urutan optimal dengan pemrograman dinamis dan bitmask, berbiaya waktu O(k²2ᵏ) dan memori O(k2ᵏ). Nearest Neighbor memilih pelanggan tersisa dengan waktu tempuh paling rendah, berbiaya waktu O(k²). Depot termasuk perjalanan pulang. Setiap pelanggan dilayani sekali, sementara ruas jalan dapat dilalui ulang.
- **Batas studi.** Kecepatan bersifat tetap selama perjalanan. Pembatasan belok berbasis relasi, akses bersyarat menurut waktu, hak prioritas ambulans, kapasitas kendaraan dan durasi layanan belum dimodelkan. Hasil lapangan memerlukan pengukuran kecepatan serta pemeriksaan pintu masuk sebenarnya.

## Berkas dan cara mengembangkan

| Lokasi | Isi |
| --- | --- |
| `src/solo/Jaringan.java` | Pembacaan OSM, penyaringan, pemetaan lokasi, dan graf per skenario |
| `src/solo/Algoritma.java` | Dijkstra, A*, Bellman-Ford, Held-Karp dan Nearest Neighbor |
| `src/solo/Studi.java` | Pengukuran, verifikasi biaya, rekonstruksi dan ekspor GeoJSON |
| `src/solo/Desktop.java`, `Peta.java` | Kontrol desktop dan peta vektor yang digambar luring |
| `src/solo/Main.java`, `Eksperimen.java` | Perintah terminal dan eksperimen berpasangan |
| `resources/data/` | Snapshot OSM, ID penanda lokasi, kecepatan, skenario, dan daftar kasus tetap |
| `test/solo/Verifikasi.java` | Uji independen algoritma dan alur Swing |
| `hasil/` | Ringkasan 108 baris A–B, 120 baris tur, 3.420 pengukuran mentah, versi JVM, sidik SHA-256 masukan, serta contoh GeoJSON |
| `Laporan-Rute-Surakarta-Java.pdf` | Empat halaman peta, tabel pengukuran Java dan interpretasi untuk artikel |

Untuk menguji asumsi kepadatan lain, ubah pengali di `resources/data/model.properties`, jalankan `java Bangun.java`, lalu ulangi eksperimen ke folder baru. Hasil pengujian referensi menggunakan konfigurasi asli. Untuk menambah lokasi, masukkan kode dan ID OSM yang ada di snapshot ke `resources/data/lokasi.tsv`. Jika lokasi dipakai dalam eksperimen tur, sesuaikan juga tabel kasus.

## Sumber

Data dan geometri turunan © OpenStreetMap contributors, lisensi Open Database License 1.0. [Atribusi OpenStreetMap](https://www.openstreetmap.org/copyright) · [Open Database License](https://opendatacommons.org/licenses/odbl/1-0/)

Metode merujuk pada [Dijkstra (1959)](https://doi.org/10.1007/BF01386390), [Bellman (1958)](https://doi.org/10.1090/qam/102435), [Hart, Nilsson dan Raphael (1968)](https://doi.org/10.1109/TSSC.1968.300136), [Held dan Karp (1962)](https://doi.org/10.1137/0110015), dan [Rosenkrantz, Stearns dan Lewis (1977)](https://doi.org/10.1137/0206041).

