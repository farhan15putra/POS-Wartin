# Changelog — POS Wartin

Semua perubahan sejak commit awal `aa4dafd` (`refine POS visual system`) sampai
`HEAD`. repository awalnya hanya frontend Vue + data mock; sekarang memiliki
backend SQLite lokal, hak akses per peran, dan tampilan mobile yang dibuat ulang.

Ringkasan: **54 file berubah, +3.938 / −434 baris**, 30 commit.

---

## 1. Fondasi & design system

- `DESIGN.md` baru: arah "Nota Warung", font, palet, aturan komponen, copy,
  motion, dan keputusan anti-generik.
- Font: **Bricolage Grotesque** untuk angka uang + satu momen brand;
  **Plus Jakarta Sans** untuk seluruh teks UI. Tidak ada Inter/Roboto/Arial.
- Token CSS di `src/styles/main.css`: `paper`, `sheet`, `ink`, `leaf`, `saffron`,
  `chili` + turunan (`line`, `muted`, `leaf-soft`, `saffron-soft`, `chili-soft`)
  dan token sidebar khusus. Dark mode memakai `data-theme`, bukan lagi hanya media
  query, sehingga bisa diganti manual.
- Utility bersama: `.dt-card`, `.dt-chip`, `.dt-icon-btn`, `.dt-primary-btn`,
  `.dt-sheet`, `.dt-sheet-panel`, `.dt-handle`, `.dt-coupon`, `.dt-skeleton`,
  `.dt-safe-bottom`, `.dt-flash`, `.dt-num`.
- Format Rupiah dinormalisasi dari NBSP menjadi spasi biasa: `Rp 12.500`.
- `index.html`: `viewport-fit=cover`, `theme-color` light/dark, manifest, ikon,
  meta PWA, dan `theme.js` yang menetapkan tema sebelum Vue mount.
- PWA: `public/manifest.webmanifest`, ikon 192/512/maskable/apple-touch
  (`scripts/make_pwa_icons.py`). **Tanpa service worker** — data kasir tidak
  di-cache diam-diam.

## 2. Backend lokal & database

- Server Node bawaan (`http`, tanpa framework) di `server/`, bind **127.0.0.1:3001**.
- SQLite via **sql.js** (WASM, tidak butuh compiler native di Windows).
  File `data/wartin.sqlite` dibuat otomatis; backup 7 terakhir di `data/backups/`.
- Tabel: `users`, `products`, `categories`, `discounts`, `ingredients`,
  `incoming`, `opname_meta`, `opname_rows`, `transactions`, `settings`, `meta`.
- Schema `users` dimigrasi otomatis dengan kolom `active`.
- Seed lengkap: 10 produk + varian, 4 kategori, 3 promo, 8 bahan, 5 penerimaan,
  6 baris opname, 8 transaksi dengan item struk, 3 akun, dan identitas toko.
- Auth: password **scrypt + salt acak** (`server/crypto.js`), cookie
  `HttpOnly; SameSite=Strict` 8 jam, rate limit 5 percobaan/15 menit,
  user nonaktif ditolak, admin terakhir tidak bisa dinonaktifkan/diturunkan.
- Endpoint:
  - `POST /api/login`, `GET /api/me`, `POST /api/logout`,
    `POST /api/change-password`
  - `GET /api/bootstrap`, `GET /api/summary`
  - `GET/PUT /api/collections/:name` (products, categories, discounts,
    ingredients, incoming)
  - `POST /api/products/:id/availability`, `PUT /api/opname`
  - `POST /api/transactions`, `POST /api/transactions/:id/status`
  - `GET /api/transactions/:id/receipt`, `GET /receipt/:id`
  - `GET/POST /api/users`, `POST /api/users/:id`,
    `POST /api/users/:id/toggle`, `GET/PUT /api/settings`
- Server juga menyajikan `dist/` + CSP, `nosniff`, `no-referrer`, `DENY`.
- Vite proxy `/api` dan `/receipt` ke port 3001; `scripts/dev.mjs` menyalakan
  keduanya dengan satu perintah `npm run dev:full`.

## 3. Frontend ↔ API

- `src/lib/api.js` (fetch same-origin), `src/lib/sync.js` (tulis fire-and-forget),
  `src/lib/roles.js` (sumber tunggal label + hak akses), `src/lib/theme.js`.
- `src/mocks/data.js` tetap dipakai sebagai **fallback** saat server mati;
  `hydrate()` menimpa data tanpa mengganti referensi reactive.
- Badge **"Lokal"** muncul di header saat backend tidak tersedia.
- Transaksi baru tersimpan ke DB dan langsung muncul di Riwayat.

## 4. Hak akses & fitur per peran

| Peran | Akses |
|---|---|
| Admin/Owner | semua modul + Kelola Akun + Pengaturan Toko |
| Kasir | Kasir, Menu, Promo, Riwayat, Profil |
| Staf Gudang | Stok, Barang Masuk, Stok Opname, Profil |

- Label ditampilkan **Admin/Owner**, ID role tetap `admin`.
- Login menampilkan **kartu pilih peran**; memilih kartu mengisi username &
  password demo, masih bisa diubah.
- **Admin/Owner**: `#/pengguna` (tambah/ubah akun, atur peran, aktif/nonaktif,
  reset password) dan `#/pengaturan` (nama toko, badge, tagline, alamat,
  telepon, footer struk — langsung dipakai di header, login, dan struk).
- **Kasir**: ringkasan pendapatan hari ini, jumlah transaksi, belum lunas,
  dan tiga transaksi terbaru di kasir.
- **Staf Gudang**: panel "Perlu perhatian" (menipis/habis) di Stok & Bahan
  dengan akses cepat opname dan tambah stok.
- **Semua peran**: `#/profil` berisi identitas, daftar akses, dan ganti password.
  Halaman/endpoint terlarang ditolak (redirect + HTTP 403).

## 5. Layar mobile (desain baru, desktop tetap dipertahankan)

- **Kasir**: grid kartu 2 kolom, pencarian & filter sticky, bottom navigation,
  bottom bar total + "Lihat keranjang", pilih meja dulu untuk dine-in,
  varian single/multi, qty satu tap, feedback masuk keranjang.
- **Keranjang**: bottom sheet yang tidak memanjang penuh layar; daftar item
  digulir di area tengah; metode bayar, kupon, total, dan tombol Bayar di footer.
- **Pembayaran**: sheet Tunai/QRIS/Transfer, input uang, nominal cepat,
  kembalian otomatis. Input **kode promo + pilihan promo aktif ada di sini**
  (bukan di beranda kasir).
- **Struk**: hasil pembayaran, nota 58mm, tiket dapur yang bisa dilipat,
  dan tombol **Cetak di halaman baru**.
- **Produk & stok**: kartu daftar dengan garis pemisah, filter cepat, form bottom
  sheet; manajemen menu, kategori, diskon, stok bahan, barang masuk, opname.
- **Laporan**: Riwayat Transaksi sebagai kartu (bukan tabel lebar), status pill,
  detail bottom sheet, dan tombol **Lihat** untuk popup resi.
- **Login & lupa password**: satu kartu kompak, tanpa hero pemasaran.
- Empty state, loading skeleton, error, reduced-motion, safe-area inset,
  target sentuh 44–48px, dan dark/light mode didukung.

## 6. Promo & diskon

- Promo bisa dibuat dengan cakupan **Semua Menu**, kategori, atau **nama menu
  tertentu** (mis. `Kopi Susu Gula Aren`) + minimum belanja.
- Kupon khusus item **hanya memotong item yang cocok**; contoh: `PROMO15` pada
  Kopi Susu Gula Aren memberi diskon kupon 15% dari item itu saja, dan tidak
  berpengaruh saat keranjang hanya berisi Air Mineral.
- Diskon ditampilkan terpisah: **Diskon menu** (promo harga produk) dan
  **Diskon kupon**.
- Chip promo menampilkan keterangan scope dan status "belum ada item cocok".

## 7. Struk & cetak

- Tombol **Lihat** di Riwayat (Admin/Owner & Kasir) membuka popup struk
  (`GET /api/transactions/:id/receipt`).
- **Cetak di halaman baru** membuka `/receipt/TRX-xxxx` — halaman berisi struk
  saja, tanpa sidebar/navigasi; `@media print` menyembunyikan toolbar.
- Seed transaksi dilengkapi item agar struk lama tidak kosong.

## 8. Header & tema

- Teks **"Online · Terminal …"** dihapus dari header mobile dan desktop.
- Tombol toggle **dark/light** di header aplikasi dan halaman login; pilihan
  disimpan di `localStorage`, default mengikuti `prefers-color-scheme`.
- Nama toko di header bersumber dari pengaturan database.

## 9. Perbaikan penting

- Sidebar dark mode: teks & ikon sebelumnya hilang karena token lama ter-override;
  sekarang punya token sendiri.
- Indikator status Riwayat: tiga ikon kecil berderet diganti satu pill ikon + teks;
  progress detail memakai 3 langkah bernomor.
- Tombol **Bayar** di kasir desktop tidak terpotong pada layar 720–768px;
  panel pesanan dibatasi tinggi dan footer tetap.
- `window.print()` dari template Vue yang error diperbaiki; cetak kini membuka
  halaman khusus.
- Nominal cepat bertipe angka diterima oleh `PaymentModal` tanpa warning prop.
- `display: contents` / `overflow-x-hidden` yang memblokir sticky diperbaiki.
- Visual "AI-looking" dikurangi: judul halaman memakai font UI (display hanya
  untuk angka), radius & shadow disederhanakan, daftar tidak berupa kartu
  seragam, dekorasi berlebih dipangkas.

## 10. Cara menjalankan

```powershell
cd C:\Users\<nama>\POS-Wartin
npm install
npm run build
npm start          # http://127.0.0.1:3001
```

Development (API + Vite sekaligus):

```powershell
npm run dev:full   # http://localhost:5173
```

Akun demo: `admin`, `kasir`, `staf-gudang` — password `wartin123`
(wajib diganti setelah masuk). Detail lengkap di `README.md` dan `DESIGN.md`.

## 11. Verifikasi

- `npm run build` sukses.
- Alur kasir → meja → item → promo saat bayar → struk → cetak halaman baru.
- Tiga peran login lewat kartu, halaman & API terlarang ditolak.
- CRUD akun, toggle aktif, guard admin terakhir, ganti password.
- Pengaturan toko dari DB tampil di form dan struk.
- Kupon khusus item: kena hanya di menu yang cocok.
- Riwayat: popup resi + tab cetak terpisah (401 tanpa login).
- Enam view mobile tanpa overflow; uji 360/390/430px light/dark; console bersih.
- Database dikembalikan ke seed bersih sebelum push.

## 12. Daftar commit

```
1eb876a promo: input dipindah ke modal pembayaran, beranda kasir bersih
223d9f1 header: buang status terminal dan tambah toggle tema terang/gelap
34cbc2d keranjang mobile: sheet tidak memanjang penuh, kontrol penting di footer
2c03b7f website kasir: promo jadi baris ringkas di atas panel, footer kembali pendek
173ae22 website kasir: input promo ikut footer tetap, tanpa scroll
dd6e331 kasir: input kode promo selalu terlihat tanpa scroll
0c7ed87 login: kartu masuk kompak tanpa hero pemasaran
958422a kasir: panel pesanan desktop tidak memotong tombol bayar
bc90b52 riwayat: tombol lihat resi dan cetak di halaman terpisah
4d3aec3 promo: atur cakupan menu/kategori dan tampilkan diskon kupon terpisah
195b1d7 perbaikan: terima nominal cepat bertipe angka pada modal bayar
4262b93 perbaikan: sidebar dark, status ringkas, promo ketik+pilih, dan visual anti-generik
071e2ff perbaikan: nama toko dinamis di header dan sinkron form pengaturan
9d99377 dokumentasi: peran, fitur baru, dan endpoint tambahan
7666cd4 profil: identitas akun, daftar akses, dan ganti kata sandi
59a4909 gudang: dashboard stok menipis dan akses cepat opname
5cbdb53 kasir: ringkasan pendapatan harian dan transaksi terbaru
5cad2ed admin: pengaturan toko tersimpan di database dan dipakai di struk
bea907e admin: kelola akun, peran, dan status aktif
76d3ecb login: kartu pilih role dan label Admin/Owner
2d4d73a integrasi frontend ke API lokal dengan fallback mock dan panduan menjalankan
b9caf40 backend lokal: SQLite, skema lengkap, auth scrypt, dan API POS
65a1cb5 dark mode: daftarkan token turunan di theme dan selaraskan warna desktop
a1b392f mobile login: masuk dan lupa password satu kolom dengan blok hijau
b140e8b mobile laporan: riwayat transaksi sebagai kartu dan detail bottom sheet
0d24f9c mobile produk dan stok: kartu daftar, filter cepat, dan form bottom sheet
b5fccbe mobile struk: hasil pembayaran, nota 58mm, dan perbaikan tombol cetak
824dcf1 mobile pembayaran: sheet tunai, QRIS, dan transfer yang ramah jempol
9e7a02b mobile kasir: grid produk, kupon, keranjang sheet, dan bottom nav
83c21cf fondasi mobile: token nota warung, PWA, dan format Rupiah
```

## 13. File baru

```
CHANGELOG.md, README.md, DESIGN.md
server/{app,auth,crypto,db,index,seed}.js
src/lib/{api,sync,roles,theme}.js
src/components/mobile/{CartSheet,CouponSheet}.vue
src/components/pos/ReceiptModal.vue
src/views/{Pengguna,Pengaturan,Profil}View.vue
public/{theme.js,manifest.webmanifest,menu-nasigorengspesial.webp}
public/icons/*.png
scripts/{dev.mjs,make_pwa_icons.py}
```

File konfigurasi yang berubah: `package.json`, `package-lock.json`,
`vite.config.js`, `index.html`, `.gitignore`.
