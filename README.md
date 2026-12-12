# POS Wartin

Aplikasi point of sale untuk warung/toko kecil. Frontend Vue 3 + Vite, backend Node
lokal dengan SQLite. Berjalan sepenuhnya di komputer sendiri, tanpa biaya hosting.

## Menjalankan (PowerShell)

Prasyarat: **Node.js 20+**.

```powershell
cd C:\Users\<nama>\POS-Wartin
npm install
npm run build
npm start
```

Buka **http://127.0.0.1:3001** di browser. Server hanya mendengar di `127.0.0.1`,
jadi tidak bisa diakses dari komputer lain.

Untuk pengembangan dengan hot reload (server API + Vite jalan bersamaan):

```powershell
npm run dev:full
```

Lalu buka **http://127.0.0.1:5173**.

## Akun demo

Halaman login menampilkan **kartu pilih peran**. Memilih kartu mengisi username
dan password demo; keduanya masih bisa diubah sebelum masuk.

| Peran | Username | Password | Akses |
|---|---|---|---|
| Admin/Owner | `admin` | `wartin123` | Semua, termasuk kelola akun & pengaturan toko |
| Kasir | `kasir` | `wartin123` | Kasir, Menu, Promo, Riwayat, Profil |
| Staf Gudang | `staf-gudang` | `wartin123` | Stok, Barang masuk, Opname, Profil |

Promo bisa dibuat dengan cakupan **Semua Menu**, kategori, atau **nama menu tertentu**
(misalnya `Kopi Susu Gula Aren`). Diskon kupon hanya memotong menu yang cocok.
Kode promo dimasukkan **saat pembayaran**, bukan di beranda kasir; di modal bayar
tersedia input kode dan pilihan promo aktif. Diskon menu dan diskon kupon
ditampilkan terpisah di keranjang.

Fitur tambahan per peran:

- **Admin/Owner:** `#/pengguna` (tambah/ubah akun, atur peran, aktifkan/nonaktifkan,
  reset kata sandi) dan `#/pengaturan` (identitas toko yang dipakai di struk).
- **Kasir:** ringkasan pendapatan hari ini dan transaksi terbaru di layar kasir.
- **Staf Gudang:** panel "Perlu perhatian" di Stok & Bahan plus akses cepat opname.
- **Semua peran:** `#/profil` untuk melihat identitas, akses, dan ganti kata sandi.

Halaman terlarang tetap ditolak: frontend mengalihkan sesuai role, dan API
mengembalikan 403 untuk endpoint yang tidak diizinkan. Akun nonaktif tidak bisa masuk.
Minimal satu Admin/Owner aktif harus selalu ada.

**Ganti kata sandi default sebelum dipakai nyata.** Endpoint:
`POST /api/change-password` dengan body `{ "current": "wartin123", "next": "..." }`
(melalui browser: bisa ditambahkan ke halaman pengaturan). Setelah ganti, sesi
lama otomatis berakhir.

## Database

- File: `data/wartin.sqlite` (dibuat otomatis saat pertama kali jalan).
- Backup otomatis: `data/backups/`, maksimal 7 file terakhir, dibuat setiap server start.
- Tabel: `users`, `products`, `categories`, `discounts`, `ingredients`, `incoming`,
  `opname_meta`, `opname_rows`, `transactions`, `meta`.
- Password disimpan sebagai hash scrypt + salt acak, bukan plaintext.
- Sesi memakai cookie `HttpOnly; SameSite=Strict` berlaku 8 jam dan tersimpan di
  memori server (restart = harus masuk lagi).
- Login dibatasi 5 percobaan per 15 menit per alamat IP.
- Tidak ada service worker. Struk dan riwayat juga disimpan di localStorage browser.

Data awal (seed) diambil dari `server/seed.js`. Untuk mengulang dari awal,
matikan server lalu hapus folder `data/`.

## Alur data

- `GET /api/bootstrap` memuat seluruh master data + transaksi.
- `PUT /api/collection/:name` menyimpan satu koleksi secara transaksional.
- `POST /api/transactions` menyimpan struk; server menentukan nomor transaksi.
- `POST /api/transactions/:id/status`, `PUT /api/opname`,
  `POST /api/products/:id/availability` untuk aksi kasir/gudang.
- `GET /api/summary` untuk ringkasan shift (admin + kasir).
- `GET /api/transactions/:id/receipt` dan `GET /receipt/:id` untuk popup resi di
  Riwayat dan halaman cetak terpisah (hanya Admin/Owner & Kasir). Tombol **Lihat**
  membuka struk, tombol **Cetak di halaman baru** membuka tab berisi struk saja.
- `GET/POST /api/users`, `POST /api/users/:id`, `POST /api/users/:id/toggle`,
  serta `GET/PUT /api/settings` untuk Admin/Owner.
- `POST /api/change-password` untuk semua peran (sesi otomatis berakhir).
- Frontend tetap bisa dipakai tanpa server (mode "Lokal") memakai data mock.

## Mode lokal dan aturan transaksi

- Hosting statis (termasuk Vercel tanpa API) memakai akun demo. Kelola akun dan
  ganti password memerlukan server toko; kredensial tidak disimpan di localStorage.
- Pengaturan toko, perubahan master data, riwayat, dan struk baru disimpan pada
  browser ini lewat `wartin-pos-data`. Data tidak dibagikan antar perangkat.
  Menghapus data browser menghapus salinan lokal. Gunakan server SQLite untuk
  operasional yang memerlukan backup dan pengelolaan akun.
- Checkout lokal memakai nomor terbesar ditambah satu dan akhiran UUID untuk
  mencegah bentrok antar perangkat. Checkout server tetap memakai nomor urut unik.
- Struk lama tanpa rincian hanya menampilkan ringkasan bertanda jelas. Rincian
  transaksi yang tidak pernah disimpan tidak dapat dipulihkan dari total saja.
- Promo harus aktif dan berada dalam periode berlaku, termasuk hari terakhir
  sampai akhir hari WIB. Validasi diulang saat checkout dan pada API.
- Diskon tidak ditumpuk: setiap item mendapat potongan terbesar antara diskon
  menu dan promo transaksi. Promo persen memakai harga dasar normal tanpa add-on.
  Promo nominal menggantikan diskon menu dalam cakupannya jika lebih besar.
  Struk memisahkan diskon menu dan tambahan potongan promo.
- Teh Panas dan Es Teh diblokir bila bahan `BHK-019` habis atau tidak ditemukan.
  Relasi bahan menu lain belum tersedia; `ingredientCodes` menampung relasi resep
  saat sudah ditentukan. Belum ada pengurangan bahan per porsi tanpa takaran resep.
- Riwayat mendukung hari ini, 7 hari, rentang tanggal, dan semua tanggal. Ringkasan
  pendapatan mengikuti periode, bukan seluruh riwayat.

Pemeriksaan regresi tanpa dependency tambahan:

```powershell
npm test
npm run build
```

Tes API memakai SQLite sementara (`WARTIN_DATA_DIR`), bukan database toko.

## Dokumen lain

- `DESIGN.md` — arah estetika, font, palet, dan aturan komponen mobile.
- `docs/` — dataset dan kebijakan privasi (jika ada).
