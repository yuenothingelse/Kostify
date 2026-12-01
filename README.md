 <div align="center">

# Kostify
**Sistem Manajemen Kost**

Proyek Object Oriented Programming  
![Java](https://img.shields.io/badge/Java-ED8B00?style=flat&logo=openjdk&logoColor=white)
![JavaFX](https://img.shields.io/badge/JavaFX-007396?style=flat&logo=java&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-8.0-4479A1?style=flat&logo=mysql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=flat&logo=docker&logoColor=white)

</div>

---

<div align="center">
  <img src="screenshots/splashscreen.png" alt="Kostify splashscreen" width="48%">
  <img src="screenshots/dashboard.png" alt="Kostify Dashboard" width="48%">
</div>

---


## Tentang Aplikasi

**Kostify** adalah aplikasi desktop untuk membantu pengelola kost mengelola kamar, penghuni, dan pembayaran sewa dalam satu sistem.

Aplikasi ini dikembangkan oleh Kelompok 5 sebagai tugas kelompok mata kuliah Pemrograman Berorientasi Objek (OOP) di Universitas Syiah Kuala.

Saat dijalankan, aplikasi akan menampilkan jendela peluncur yang mengaktifkan server lokal, kemudian membuka antarmuka Kostify melalui browser. Seluruh data aplikasi disimpan dalam database MySQL.

## Tujuan

Pengelolaan kost secara manual dapat menyulitkan pengelola dalam memantau ketersediaan kamar, data penghuni, pembayaran sewa, dan tunggakan.

Kostify dikembangkan untuk membantu proses tersebut melalui beberapa fungsi utama:

- Memantau status kamar, baik terisi maupun kosong.
- Mengelola data penghuni dari proses masuk hingga keluar.
- Membuat tagihan sewa bulanan secara otomatis.
- Mencatat pembayaran lunas, pembayaran 50/50, dan cicilan.
- Menyimpan bukti pembayaran.
- Menampilkan ringkasan pendapatan dan tunggakan melalui dashboard.

Dari sisi akademik, proyek ini menjadi sarana penerapan konsep Object Oriented Programming, seperti enkapsulasi, pemisahan tanggung jawab kelas, dan arsitektur berlapis dalam aplikasi berbasis database.

---

## Fitur

| Fitur | Deskripsi |
| --- | --- |
| Login Pengelola | Autentikasi menggunakan email dan password admin |
| Dashboard | Menampilkan jumlah kamar, pendapatan, dan tunggakan |
| Manajemen Kamar | Menambah, mengubah, menghapus, mencari, dan memfilter kamar |
| Manajemen Penghuni | Mengelola data penghuni dan status keluar |
| Tagihan Otomatis | Membuat tagihan bulanan untuk setiap penghuni aktif |
| Metode Pembayaran | Mendukung pembayaran lunas, 50/50, dan cicilan |
| Bukti Pembayaran | Mengunggah bukti transfer dalam format JPG atau PNG |
| Status Tagihan | Memantau status belum lunas, sebagian, lunas, dan jatuh tempo |
| Riwayat Pembayaran | Menampilkan nominal, tanggal, dan bukti pembayaran |

---

### Metode Pembayaran

| Metode | Jumlah Pembayaran | Status Lunas |
| --- | --- | --- |
| Lunas Langsung | 1 kali pembayaran penuh | Otomatis |
| 50/50 | 2 kali pembayaran, masing-masing 50% | Otomatis setelah pembayaran kedua |
| Cicilan | Nominal dan jumlah pembayaran fleksibel | Manual melalui tombol Tandai Lunas |

Setiap pembayaran wajib menyertakan bukti transfer. Metode pembayaran dipilih pada input pertama dan tidak dapat diubah setelahnya.

---

## Teknologi

| Teknologi | Kegunaan |
| --- | --- |
| Java | Bahasa pemrograman utama |
| JavaFX | Jendela peluncur aplikasi |
| HTTP Server | Menyediakan server lokal dan API |
| HTML, CSS, JavaScript | Antarmuka pengguna |
| MySQL 8.0 | Sistem manajemen database |
| MySQL Connector/J | Koneksi database melalui JDBC |
| Docker | Menjalankan database MySQL |
| Make | Otomatisasi dependensi, kompilasi, dan menjalankan aplikasi |

---

## Arsitektur

```mermaid
flowchart LR
    B["Browser<br/>HTML / CSS / JS"] -->|"HTTP /api/..."| M["MainApp<br/>JavaFX + HTTP Server"]
    M --> F["FrontendBridge"]
    F --> S["KostService<br/>TagihanOtomatisService"]
    S --> D["DAO<br/>JDBC"]
    D --> DB[("MySQL<br/>kostify_db")]
    S --> U["uploads/bukti<br/>Foto Pembayaran"]
```

---

## Struktur Proyek

```text
Kostify/
├── Makefile
├── database/
│   └── schema.sql
├── lib/
├── uploads/
│   └── bukti/
└── src/main/
    ├── java/com/kostify/
    │   ├── MainApp.java
    │   ├── config/
    │   ├── model/
    │   ├── dao/
    │   ├── service/
    │   └── bridge/
    └── resources/ui/
        ├── index.html
        ├── css/
        └── js/
```
---

## Persyaratan

Sebelum menjalankan aplikasi, pastikan perangkat telah memiliki:

- JDK 21 atau lebih baru.
- Docker untuk menjalankan MySQL, atau MySQL 8.0 yang sudah terpasang.
- Make dan curl.
- Browser modern seperti Chrome, Firefox, Safari, atau Edge.

Secara default, dependensi JavaFX diunduh untuk macOS Apple Silicon. Untuk sistem operasi lain, sesuaikan konfigurasi platform pada `Makefile`.

---

## Instalasi dan Menjalankan

### 1. Clone Repository

```bash
git clone https://github.com/yuenothingelse/Kostify.git
cd Kostify
```

### 2. Unduh Dependensi

```bash
make deps
```

Perintah ini mengunduh JavaFX dan MySQL Connector/J yang diperlukan oleh aplikasi.

### 3. Jalankan Database

```bash
make db-up
```

Perintah tersebut menjalankan container MySQL dengan konfigurasi berikut:

| Konfigurasi | Nilai |
| --- | --- |
| Container | `kostify-mysql` |
| Database | `kostify_db` |
| Port | `3306` |
| Username | `root` |
| Password | `rootpass` |

### 4. Impor Database

Untuk database baru, jalankan:

```bash
docker exec -i kostify-mysql mysql -uroot -prootpass < database/schema.sql
```

Langkah ini dilakukan satu kali untuk database baru.

### 5. Jalankan Aplikasi

```bash
make run
```

Jendela peluncur Kostify akan muncul dan browser terbuka secara otomatis.

Untuk menghentikan aplikasi, tutup jendela peluncur yang sedang aktif.

### Perintah Tambahan

| Perintah | Fungsi |
| --- | --- |
| `make help` | Menampilkan daftar perintah |
| `make compile` | Mengompilasi kode aplikasi |
| `make db-down` | Menghentikan container database |
| `make clean` | Menghapus hasil kompilasi |

Konfigurasi koneksi database dapat ditemukan pada:

`src/main/java/com/kostify/config/DatabaseConfig.java`

Sesuaikan konfigurasi tersebut apabila menggunakan port, username, atau password MySQL yang berbeda.

---

## Akun Demo

| Email | Password |
| --- | --- |
| `admin@kostify.id` | `admin123` |

Database juga menyediakan enam kamar contoh, yaitu A1–A4 dan B1–B2.

## Contoh Penggunaan

### 1. Menambahkan Penghuni

1. Login menggunakan akun demo.
2. Buka menu Penghuni.
3. Tekan tombol Tambah.
4. Isi data penghuni dan pilih kamar yang tersedia.
5. Simpan data penghuni.

Setelah penghuni berhasil ditambahkan, status kamar akan berubah menjadi Terisi dan tagihan bulan berjalan akan dibuat pada menu Pembayaran.

### 2. Pembayaran 50/50

Contoh tagihan sebesar Rp1.500.000.

1. Buka menu Pembayaran.
2. Pilih tagihan yang ingin dibayar.
3. Tekan Input Pembayaran.
4. Pilih metode 50/50.
5. Nominal pembayaran pertama akan terisi Rp750.000.
6. Unggah bukti transfer dan simpan pembayaran.
7. Lakukan pembayaran termin kedua untuk menyelesaikan tagihan.

### 3. Pembayaran Cicilan

Contoh tagihan sebesar Rp1.500.000.

1. Pilih metode Cicil.
2. Masukkan nominal pembayaran pertama sebesar Rp500.000.
3. Unggah bukti transfer dan simpan.
4. Tambahkan cicilan berikutnya sesuai sisa tagihan.
5. Setelah seluruh pembayaran selesai, tekan Tandai Lunas.

### 4. Pembayaran Lunas Langsung

Pilih metode Lunas Langsung, masukkan nominal penuh, unggah bukti transfer, lalu simpan pembayaran.

Status tagihan akan berubah menjadi Lunas secara otomatis.

---

## Dokumentasi Database

Skema database dapat ditemukan pada:

[`database/schema.sql`](database/schema.sql)

Database Kostify terdiri dari beberapa tabel utama:

- `PENGELOLA` — menyimpan data akun pengelola.
- `KAMAR` — menyimpan informasi kamar dan harga sewa.
- `PENGHUNI` — menyimpan data penghuni kost.
- `PEMBAYARAN` — menyimpan tagihan sewa bulanan.
- `PEMBAYARAN_DETAIL` — menyimpan rincian pembayaran dan bukti transfer.

---

## Tim Pengembang

Proyek ini dikembangkan oleh Kelompok 5 untuk mata kuliah Pemrograman Berorientasi Objek di Universitas Syiah Kuala.

| Nama | NIM |
| --- | --- |
| Siti Tara Maisura | 250810701100012 |
| M.Dzaky Syraj | 250810701100051 |
| Mirza Nur Akhyar | 250810701100087 |
| T. Haikal Saputra | 250810701100112 |

## Maintainer

Mirza Nur Akhyar

GitHub: [@yuenothingelse](https://github.com/yuenothingelse)

## Lisensi

Lihat berkas [LICENSE](LICENSE) untuk informasi lisensi proyek.

---

---

<div align="center">

**Dibuat dengan Java ☕ untuk memudahkan pengelolaan kost**

</div>

