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

| Username | Password | Role |
|---|---|---|
| `admin` | `wartin123` | Admin (semua menu) |
| `kasir` | `wartin123` | Kasir (kasir, menu, diskon, riwayat) |
| `staf-gudang` | `wartin123` | Gudang (stok, barang masuk, opname) |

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
- Tidak ada service worker dan tidak ada cache data transaksi di browser.

Data awal (seed) diambil dari `server/seed.js`. Untuk mengulang dari awal,
matikan server lalu hapus folder `data/`.

## Alur data

- `GET /api/bootstrap` memuat seluruh master data + transaksi.
- `PUT /api/collection/:name` menyimpan satu koleksi secara transaksional.
- `POST /api/transactions` menyimpan struk; server menentukan nomor transaksi.
- `POST /api/transactions/:id/status`, `PUT /api/opname`,
  `POST /api/products/:id/availability` untuk aksi kasir/gudang.
- Frontend tetap bisa dipakai tanpa server (mode "Lokal") memakai data mock.

## Dokumen lain

- `DESIGN.md` — arah estetika, font, palet, dan aturan komponen mobile.
- `docs/` — dataset dan kebijakan privasi (jika ada).
