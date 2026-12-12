# Bug List — WARTIN POS

**Aplikasi:** https://pos-wartin.vercel.app/#/kasir
**Tanggal review:** 12 Desember 2026
**Metode:** Pengujian manual end-to-end (desktop + mobile viewport, 3 role: Kasir / Admin / Staf Gudang) + inspeksi network log & console
**Verdict keseluruhan:** 7.5 / 10

---

## Ringkasan

| No | Prioritas | Bug | Lokasi | Status Fitur |
|----|-----------|-----|--------|--------------|
| 1 | KRITIS | Struk transaksi lama tidak bisa dibuka — "Struk tidak ditemukan" | Kasir > Riwayat | Rusak total |
| 2 | HIGH | Halaman dependen-server mati (Pengaturan Toko, Kelola Akun, Ganti Password) | Admin | Rusak total |
| 3 | HIGH | ID transaksi duplikat (TRX-0042 muncul 2x) | Kasir > Riwayat | Rusak sebagian |
| 4 | HIGH | Promo kadaluarsa masih berstatus "Aktif" dan bisa dipakai checkout | Admin > Diskon | Logika salah |
| 5 | MEDIUM | Rumus harga coret salah (dihitung dari harga akhir, bukan harga asli) | Manajemen Menu + Katalog | Tampilan salah |
| 6 | MEDIUM | Double discount: promo transaksi dihitung dari harga yang sudah dipotong promo menu | Kasir > Order | Matematika salah |
| 7 | LOW | Step 2 lupa password muncul di bawah step 1, bukan menggantikan | Login > Lupa Password | UX |
| 8 | LOW | Stok bahan habis tidak memblokir menu terkait | Admin > Stok + Kasir > Katalog | Logika salah |
| 9 | LOW | Riwayat klaim "penjualan harian" tapi tidak ada filter tanggal | Kasir > Riwayat | Fitur kurang |

Total: **1 KRITIS · 3 HIGH · 2 MEDIUM · 3 LOW**

---

## Detail Bug

### 1. KRITIS — Struk transaksi lama tidak bisa dibuka

- **Lokasi:** Kasir > Riwayat Transaksi > klik "Lihat Struk"
- **Reproduksi:**
  1. Buka menu Riwayat.
  2. Klik transaksi mana pun (lama maupun baru).
  3. Modal muncul: **"Struk tidak ditemukan"** — 100% gagal, semua transaksi.
- **Akar masalah (dari network log):** Frontend memanggil API yang tidak ada di deployment Vercel:
  - `GET /api/transactions/{id}/receipt` → **404**
  - `GET /api/me` → **404**
  - `GET /api/health` → **404**

  Aplikasi tampaknya didesain hybrid (frontend static di Vercel + server lokal), tapi di produksi tidak ada backend-nya sama sekali.
- **Dampak:** Bukti transaksi tidak bisa ditampilkan ulang; tidak ada dasar refund/reprint. Untuk POS, ini fatal secara operasional.
- **Saran fix:** Deploy backend (Vercel Functions / server terpisah) atau fallback struk dari localStorage sehingga struk transaksi terbaru tetap bisa dirender offline. Endpoint `/api/health` juga perlu ada agar health check tidak selalu merah.

### 2. HIGH — Halaman dependen-server mati total

- **Lokasi:** Admin > Pengaturan Toko; Admin > Kelola Akun; Profil > Ganti Password
- **Reproduksi:**
  1. Login sebagai Admin, buka Pengaturan Toko → halaman kosong.
  2. Buka Kelola Akun → halaman kosong.
  3. Profil > Ganti Password → tombol disabled permanen.
- **Akar masalah:** Sama dengan bug #1 — fitur membutuhkan server lokal yang tidak berjalan. Teks hint **"Jalankan `npm start`"** bocor ke UI produksi (terlihat di Profil), indikasi konfigurasi environment belum dipisah antara dev dan produksi.
- **Dampak:** Admin tidak bisa kelola user, tidak bisa ubah info toko di struk, user tidak bisa ganti password sendiri (risiko keamanan + beban admin).
- **Saran fix:** Pindahkan dependensi ini ke API produksi, atau sembunyikan menu + tampilkan pesan yang jelas ("fitur tersedia saat terhubung ke server toko") alih-alih halaman blank. Hapus hint `npm start` dari build produksi.

### 3. HIGH — ID transaksi duplikat

- **Lokasi:** Kasir > Riwayat Transaksi
- **Reproduksi:**
  1. Lakukan transaksi baru pada 12 Des 2026.
  2. Urutkan/lihat daftar riwayat → ada **dua baris TRX-0042**: satu transaksi baru hari ini, satu seed dari 05 Nov 2026.
- **Akar masalah:** Generator ID transaksi hanya menghitung jumlah transaksi (`count + 1`), tidak mengambil nomor terbesar yang sudah ada. Ketika seed data + transaksi uji bertabrakan, nomor sama terlahir dua kali.
- **Dampak:** ID bukan lagi identifier unik — pencarian struk per-ID bisa salah sasaran, laporan penjualan bisa double-count.
- **Saran fix:** Generate ID dari `max(nomor_eksis) + 1`, atau pakai counter persist/UUID + timestamp. Tambahkan unique constraint di storage.

### 4. HIGH — Promo kadaluarsa tetap "Aktif" dan bisa dipakai

- **Lokasi:** Admin > Diskon & Promo; berdampak ke checkout Kasir
- **Reproduksi:**
  1. Buka Daftar Promo → PROMO15 (periode berlaku 01–30 Nov 2026) tampil berstatus **"Aktif"** padahal hari ini 12 Des 2026.
  2. Di Kasir, terapkan PROMO15 ke order → diskon tetap terhitung dan checkout sukses.
- **Akar masalah:** Tidak ada validasi tanggal berlaku (`startDate`/`endDate`) saat load daftar promo maupun saat apply promo — status hanya flag boolean statis.
- **Dampak:** Diskon bocor di luar periode kampanye → margin tergerus tanpa jejak.
- **Saran fix:** Validasi `now >= startDate && now <= endDate` di dua titik: saat menampilkan status di daftar promo, dan saat apply promo di checkout (tolak dengan pesan "Promo sudah berakhir").

### 5. MEDIUM — Rumus harga coret salah

- **Lokasi:** Admin > Manajemen Menu (form + katalog), juga terlihat di menu existing
- **Reproduksi (dibuktikan dengan menu baru):**
  1. Buat menu baru "Es Kopi Susu Review" — harga 18.000, diskon 15%.
  2. Katalog menampilkan harga akhir **Rp 15.300** (benar: 18.000 × 0,85) tapi harga coret **Rp 18.900** (salah).
  3. 18.900 = 18.000 × 1,05 — angka 1,05 tidak berasal dari input mana pun. Pola sama ada di menu existing (Kopi Susu Gula Aren).
- **Akar masalah:** UI menghitung harga coret dari harga akhir yang sudah didiskon (kemungkinan `priceBefore = discounted × (1 + markup)` atau memakai variabel salah), bukan menampilkan `price` asli.
- **Dampak:** Menyesatkan pembeli — harga "asli" yang ditampilkan tidak pernah ada. Perlu dicatat: perhitungan di struk/receipt tetap benar (subtotal dihitung dari 18.000), jadi ini murni bug tampilan katalog.
- **Saran fix:** Harga coret harus selalu = `price` asli sebelum diskon menu. Satu sumber kebenaran: tampilkan `price` dicoret + `finalPrice` aktif.

### 6. MEDIUM — Double discount pada promo bertumpuk

- **Lokasi:** Kasir > Order (item berpromo menu + promo transaksi PROMO15)
- **Reproduksi:**
  1. Order item yang punya promo menu (harga 18.000 → 15.300).
  2. Apply PROMO15 di level transaksi.
  3. Diskon transaksi dihitung dari **15.300** (15.300 × 0,85 = 13.005), bukan dari harga asli 18.000.
- **Akar masalah:** Urutan perhitungan diskon tidak didefinisikan — diskon transaksi diterapkan ke subtotal yang sudah terdiskon, sehingga diskon efektif jadi majemuk (±28% dari harga asli, bukan 15%).
- **Dampak:** Total bayar lebih rendah dari yang seharusnya; laporan penjualan & pajak ikut meleset.
- **Saran fix:** Tentukan dan dokumentasikan urutan diskon (mis. diskon menu dulu, lalu promo transaksi dihitung dari harga normal — atau kebalikannya), dan tampilkan rincian dua diskon terpisah di struk.

### 7. LOW — Layout form lupa password

- **Lokasi:** Login > Lupa Password
- **Reproduksi:** Isi email di step 1, klik kirim → **step 2 ("cek email Anda") muncul di bawah step 1**, bukan menggantikan step 1.
- **Akar masalah:** State step tidak menyembunyikan form sebelumnya (hanya render bertambah).
- **Saran fix:** Render bersyarat — hanya tampilkan satu step aktif, atau ganti konten card saat transisi.

### 8. LOW — Stok bahan habis tidak memblokir menu

- **Lokasi:** Admin > Stok Bahan; berdampak ke Kasir > Katalog
- **Reproduksi:**
  1. Stok "Teh Melati" = **0 g**.
  2. Menu "Teh Panas" yang memakai bahan itu **masih tampil dan bisa diorder** di Kasir.
- **Akar masalah:** Tidak ada sinkronisasi ketersediaan menu ↔ stok bahan (resep tidak divalidasi saat load katalog).
- **Dampak:** Kasir bisa menjual menu yang secara bahan tidak bisa dibuat → komplain pelanggan di meja.
- **Saran fix:** Hitung ketersediaan menu dari stok bahan (menu otomatis "Habis" saat salah satu bahan resep 0), dan validasi ulang saat checkout.

### 9. LOW — Riwayat tanpa filter tanggal

- **Lokasi:** Kasir > Riwayat Transaksi
- **Reproduksi:** Buka Riwayat → header menyebut "Penjualan Harian", tapi tidak ada picker tanggal/filter periode; semua transaksi tampil dalam satu daftar.
- **Akar masalah:** Fitur filter belum diimplementasi padahal klaim fungsionalnya ada di label halaman.
- **Saran fix:** Tambahkan filter tanggal (hari ini / 7 hari / rentang custom) dan jumlahkan total per periode terpilih — sekaligus memperkuat fungsi rekap harian kasir.

---

## Urutan Prioritas Perbaikan yang Disarankan

1. **Sebelum apa pun:** putuskan arsitektur backend (bug #1 & #2 satu akar masalah) — deploy API produksi atau fallback localStorage.
2. **Sprint ini:** fix ID duplikat (#3) dan validasi tanggal promo (#4) — keduanya merusak data dan uang secara langsung.
3. **Berikutnya:** rumus harga coret (#5) dan aturan double discount (#6) — konsistensi harga.
4. **Polish:** layout lupa password (#7), gating stok (#8), filter tanggal riwayat (#9).

## Catatan Positif (bukan bug)

- Matematika harga, kembalian Tunai, dan subtotal di struk **akurat**.
- Pembayaran Tunai & QRIS sukses end-to-end dengan struk + kitchen ticket.
- RBAC 3 role berfungsi (menu Admin/Staf Gudang tidak bocor ke Kasir).
- Dark mode dan tampilan mobile responsive rapi.
- Console JS bersih, tanpa error render.

## Bukti Screenshot

Tersedia di folder `review/` (34 file), antara lain:

- `09-riwayat.png` — duplikat TRX-0042
- `10-13-*.png` — "Struk tidak ditemukan"
- `14-menu-mgmt.png`, `27-*.png` — harga coret 18.900
- `15-diskon.png` — PROMO15 expired tapi "Aktif"
- `16-profil.png` — banner "Server lokal belum berjalan" + hint `npm start`
- `30-31-*.png` — Pengaturan Toko & Kelola Akun blank
- `32-33-*.png` — lupa password step bertumpuk
