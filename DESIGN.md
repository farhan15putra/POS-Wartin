# DESIGN.md — POS-Wartin Mobile

Dokumen ini mengunci arah visual untuk layar mobile. Desktop sengaja dipertahankan;
semua aturan di bawah berlaku untuk lebar **< 768px** dan untuk komponen bersama
(sheet, modal, toast) saat tampil di ponsel.

## 1. Arah: "Nota Warung"

Sumber bentuknya bukan dashboard kantor, melainkan kertas nota, kupon, dan papan
harga warung. Hasilnya harus terasa **hangat, cepat dibaca, dan bisa dipakai satu
tangan di tempat ramai** — bukan halaman admin yang dikecilkan.

Keputusan yang sengaja dihindari:

- krema hangat + serif kontras tinggi + aksen terracotta (cliché hasil generatif);
- kartu SaaS ber-radius seragam, shadow abu-abu lembut, gradient ungu di atas putih;
- label ALL-CAPS, eyebrow di atas setiap judul, string meta dengan tanda `·`,
  panah `→` di akhir tombol, dan near-black `#111` sebagai netral.

**Hero** di layar kasir bukan headline, melainkan angka total yang bisa langsung
ditindaklanjuti. Tipografi dan warna bekerja untuk angka itu.

## 2. Tipografi

| Peran | Font | Bobot / perlakuan |
|---|---|---|
| Angka, total, judul layar | **Bricolage Grotesque** | 700–800, `letter-spacing: -0.03em`, `font-variant-numeric: tabular-nums` |
| Teks UI, label, input | **Plus Jakarta Sans** | 400 / 500 / 600; label 13–14px, sentence case |

Satu keluarga untuk display dan satu untuk UI — keduanya berbeda jelas. Tidak ada
Inter, Roboto, atau Arial. Panjang baris teks penjelasan dibatasi ~65 karakter.
Uang selalu ditulis `Rp 12.500` (spasi biasa, bukan NBSP dari `Intl`).

Skala mobile: `12 / 13 / 14 / 16 / 20 / 26 / 34` px. Total transaksi memakai 34px,
judul layar 26px, harga produk 16px.

## 3. Palet

Token didefinisikan di `@theme` (`src/styles/main.css`) sehingga utility Tailwind
`bg-paper`, `text-ink`, `bg-leaf`, `text-saffron`, `bg-chili` tersedia. Override dark
mode memakai `@media (prefers-color-scheme: dark)` pada `:root` (tanpa layer), jadi
menang atas definisi `@theme`.

| Token | Light | Dark | Peran |
|---|---|---|---|
| `--color-canvas` | `#F1F2F0` | `#181614` | Latar paling belakang |
| `--color-paper` | `#FAF7F5` | `#21150F` | Latar utama, kertas nota |
| `--color-sheet` | `#FFFFFF` | `#2C1B13` | Kartu, sheet, input |
| `--color-ink` | `#32160B` | `#FFFAF3` | Teks dan garis |
| `--color-leaf` | `#F26A13` | `#F6A45F` | Aksi utama, konfirmasi, sukses |
| `--color-saffron` | `#F5A623` | `#F5BD52` | Kupon, promo, sorotan |
| `--color-chili` | `#B42318` | `#F07A63` | Error, batal, stok habis |

Turunan: `--color-line` = tinta 14%, `--color-muted` = tinta 66%,
`--color-leaf-soft` = orange 10%, `--color-saffron-soft` = amber 16%,
`--color-chili-soft` = cabe 10%. Kontras teks terhadap latar minimum 4.5:1.

Semua token turunan **harus** didefinisikan di dalam `@theme`, bukan hanya di
`:root` — Tailwind v4 hanya membuat utility (`text-muted`, `bg-leaf-soft`,
`border-line`) dari token `@theme`. Override dark mode tetap ditaruh di `:root`
di dalam `@media (prefers-color-scheme: dark)` tanpa layer supaya menang atas
nilai `@theme`. Token lama (`--color-surface`, `--color-on-surface`, dll.) juga
di-override agar halaman desktop ikut gelap. Struk sengaja tetap kertas putih
di dark mode karena merepresentasikan kertas fisik.

## 4. Komponen

- **Radius tidak seragam.** Kontrol/input 10px, kartu 16px, bottom sheet 20px 20px 0 0,
  tombol aksi utama pill 999px, chip 999px. Satu radius untuk semua = kartu SaaS.
- **Border & shadow.** Garis 1px tinta 12%. Shadow `0 2px 0 rgb(ink / 10%)` — efek
  kertas bertumpuk, bukan `rgba(0,0,0,.1)` blur 24px.
- **Kupon & struk.** Takikan samping memakai `clip-path` dua lingkaran; garis
  putus-putus hanya sebagai pemisah baris pada nota/kupon.
- **Target sentuh.** Minimum 48×48px untuk aksi utama, 44×44px untuk aksi sekunder.
  Jarak antar tombol berbahaya (hapus vs tambah) minimal 8px.
- **Bottom sheet.** Handle 36×4px, sudut atas 20px, footer sticky,
  `padding-bottom: calc(16px + env(safe-area-inset-bottom))`, scrim tinta 45%.
  Sheet dipakai untuk keranjang, kupon, pembayaran, pilih meja, varian, dan detail.
- **Bottom bar kasir.** Tinggi 72px + safe-area, tetap terlihat saat grid digulir.
- **State.** Kosong selalu punya ajakan dan tombol; loading memakai skeleton abu-abu
  tinta 8%; error menjelaskan apa yang salah dan apa yang bisa dilakukan, tanpa
  kata "maaf" atau pesan kabur.
- **Dark mode.** Tidak ada warna hardcode di komponen; semua memakai token. Gambar
  produk tidak diubah.

## 5. Copy

- Sentence case. "Pilih meja dulu", "Lihat keranjang", "Bayar Rp 47.600".
- Nama aksi konsisten dari tombol ke notifikasi: "Simpan" → "Tersimpan".
- Error aktif dan spesifik: "Kode promo tidak ditemukan atau sudah tidak aktif".
- Tidak ada "could potentially", tidak ada ALL-CAPS dekoratif, tidak ada tanda `·`
  atau `→` sebagai hiasan. Pisahkan metadata menjadi baris tersendiri.

## 6. Motion

Dua animasi yang diizinkan: sheet masuk/keluar (220ms `cubic-bezier(.22,1,.36,1)`)
dan kilau 450ms saat item masuk keranjang. Transisi view 180ms boleh tetap ada.
Dilarang: stagger per kartu, hover translate, animasi dekoratif saat idle. Semua
animasi dimatikan oleh `prefers-reduced-motion: reduce`.

## 7. Respons & PWA

- Mobile-first: implementasi baru aktif di `<768px`; markup desktop lama dibungkus
  `hidden md:block` dan tidak diubah perilakunya.
- `index.html`: `viewport-fit=cover`, dua `theme-color` (light/dark), manifest,
  `apple-mobile-web-app-capable`, `apple-touch-icon`.
- Ikon 192/512/180px digenerate oleh `scripts/make_pwa_icons.py` (Pillow).
- Tidak ada service worker: ini POS, data stok dan keranjang tidak boleh di-cache
  diam-diam. PWA hanya sampai "bisa dipasang ke home screen".

## 8. Perintah (PowerShell)

```powershell
cd C:\Users\<nama>\POS-Wartin
npm install
npm run dev
npm run build
npx playwright test        # opsional, untuk pemeriksaan console
```

Commit per layar: fondasi, kasir, keranjang & pembayaran, struk, produk & stok,
laporan (riwayat), login, plus satu commit perbaikan token dark mode.

## 10. Pass anti-generik (referensi POS)

Setelah review pengguna, tampilan dirapikan berdasarkan pola POS nyata, bukan
eksperimen visual baru. Font dan elemen tetap sama.

Temuan yang dipakai:

- **NN/g, *Touch Targets on Touchscreens*:** target sentuh minimal 1cm × 1cm dan
  perlu jarak antar target. Ini membenarkan tombol 44–48px dan jarak 8px.
- **Pola POS (Square/Toast/Moka/Loyverse):** layar kasir adalah alur kerja, bukan
  brosur. Informasi rapat dan mudah dipindai, satu aksi utama per layar, status
  berupa label teks + warna, kontrol numerik besar, tanpa ilustrasi dekoratif.

Yang diubah:

- Judul halaman memakai **font UI** (`font-bold` 20px); Bricolage tetap hanya
  untuk angka uang dan satu momen brand di login. Sebelumnya semua judul memakai
  display extrabold — salah satu *tell* hasil generatif.
- Radius kartu 16px → 12px, shadow dihapus, daftar digabung dalam satu kartu
  dengan garis pemisah. Tidak ada lagi "kartu seragam" untuk setiap baris.
- Status transaksi: satu pill berisi ikon + teks, bukan tiga ikon kecil berderet.
- Kupon: input kode **dan** pilihan promo aktif hadir langsung di keranjang;
  takikan kupon tetap dipakai hanya pada kartu promo.
- Sidebar memakai token tersendiri (`--color-sidebar`, `--color-on-sidebar`,
  `--color-sidebar-muted`) supaya teks dan ikon tidak ikut terang/hilang saat
  tema diganti.

## 11. Verifikasi

Setiap layer di-build dan dijalankan di browser untuk memeriksa console error,
horizontal overflow, dan alur utama. Hasil terakhir: build sukses, alur
kasir → bayar → struk bersih, enam view mobile tanpa overflow, dan pemeriksaan
pada 360 / 390 / 430 px dalam mode light dan dark tanpa console error.

Pemeriksaan memakai Playwright dari luar repo (tidak menambah dependency aplikasi).
Untuk menjalankan ulang di PowerShell dari folder repo:

```powershell
npm run build
npm run dev
```

Lalu buka `http://localhost:5173` di Chrome dan pilih device toolbar 390×844,
aktifkan *Emulate CSS prefers-color-scheme: dark* untuk mengecek mode gelap.

## 9. Keputusan yang dikonfirmasi

- Desktop dipertahankan; mobile bukan sekadar versi kecil.
- "Laporan" = layar Riwayat Transaksi yang di-redesain, tanpa route baru.
- Meja wajib dipilih untuk dine-in sebelum menambah item; take-away tetap ada.
- Kupon promo bisa dipilih dari daftar promo aktif kapan saja; input kode manual
  tetap ada. Tidak ada perubahan pada perhitungan diskon.
- Cetak struk tetap `window.print()` (bug pemanggilan dari template diperbaiki).
- PWA hanya manifest + ikon + theme-color, tanpa service worker.
