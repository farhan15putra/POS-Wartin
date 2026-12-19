# Prompt Claude: Catatan Asistensi PBO POS Wartin

Jalankan prompt ini di Claude Code dari root repo `POS-Wartin`.

## Tugas

Buat **`catatan-asistensi-rubrik-oop-pos-wartin.pdf`** dalam bahasa Indonesia. Target 2 halaman A4, maksimal 3 jika perlu agar kode terbaca. Pakai catatan di bawah sebagai peta sumber. Cek kembali nomor baris di kode aktif sebelum membuat PDF. Jangan ubah source aplikasi, buat class diagram baru, atau menulis data ke database toko.

Untuk tiap rubrik, tulis apa yang diterapkan, fungsi praktisnya, dan lokasi dalam format `path/nama.file:baris-awal–baris-akhir`. Tampilkan kutipan kode pendek untuk strategi promo, exception, dan JDBC; jangan salin seluruh file. Bedakan contoh kode produksi dari bukti pengujian. Untuk class diagram, tulis **menunggu penyesuaian diagram kelompok**, bukan sudah cocok.

## Peta bukti

Path Java di bawah relatif ke `backend/src/main/java/id/wartin/pos/`, kecuali jika diawali `backend/` atau `src/`.

| Rubrik | Bukti dan hal yang dijelaskan |
| --- | --- |
| 1. Class Diagram | Belum dibandingkan dengan diagram kelompok. Relasi aktual: `PromoDiscount` mengimplementasikan `DiscountPolicy`; `Amount` dan `Percent` mewarisi `PromoDiscount` (`rules/PromoDiscount.java:9-13,32-64`). `ApiController` memakai `TransactionService` (`web/ApiController.java:175-179`), yang memakai `CollectionsRepository` (`transactions/TransactionService.java:33-41`). `Product` memiliki `List<Group>` dan `Group` memiliki `List<Option>` (`rules/PosModels.java:16-21,30-45`). |
| 2. Inheritance | `Amount` dan `Percent` masing-masing `extends PromoDiscount` dan override `calculate(...)` untuk rumus rupiah dan persen (`rules/PromoDiscount.java:32-64`). `ApiException extends RuntimeException` adalah bukti tambahan (`web/ApiException.java:4`). |
| 3. Abstract | `abstract class PromoDiscount` menyimpan nilai promo. `additionalDiscount(...)` menetapkan potongan minimum nol; `protected abstract double calculate(...)` mendelegasikan rumus ke subclass (`rules/PromoDiscount.java:13-30`). |
| 4. Interface | `DiscountPolicy` mendeklarasikan `additionalDiscount(List<Line>)`. `PromoDiscount implements DiscountPolicy`, dan `PosRules` memanggil perhitungan melalui variabel bertipe interface (`rules/PromoDiscount.java:9-26`, `rules/PosRules.java:79-80`). |
| 5. Java Collection | `ArrayList` menampung item checkout; `LinkedHashSet` mendeteksi pilihan varian duplikat (`transactions/TransactionService.java:103-109,136-148`). `ArrayList` menampung parameter batch, `HashSet` mendeteksi ID ganda, dan `LinkedHashMap` memetakan kolom SQL ke objek (`data/CollectionsRepository.java:119-130,250-259`). |
| 6. Exception | Checkout melempar `ApiException(400, ...)` ketika uang tunai kurang (`transactions/TransactionService.java:188-192`). Handler memetakan status dan pesan menjadi respons JSON (`web/ApiExceptionHandler.java:18-27`). ID ganda juga ditolak sebelum koleksi lama dihapus (`data/CollectionsRepository.java:119-130`). |
| 7. MVC | View: `finishPayment()` di `src/views/KasirView.vue:217-261`; `src/lib/sync.js:19-28` memanggil API checkout saat online (`src/lib/api.js:32`). Controller: `POST /api/transactions` di `web/ApiController.java:175-179`. Model dan layanan: `rules/PosModels.java:81-107` dan `transactions/TransactionService.java:94-109,165-211`. Sebut pemisahan ini sebagai Vue untuk view dan Spring MVC REST untuk backend. |
| 8. JDBC | `backend/pom.xml:29-40` memasang Spring JDBC dan driver SQLite. `config/DataSourceConfig.java:23-32` membuat datasource. SQL berparameter untuk menulis transaksi ada di `data/CollectionsRepository.java:175-181`; `JdbcTemplate.query(...)` dan pemetaan hasil ada di baris 250–259. Checkout menjalankan insert dan update metadata dalam satu transaksi (`transactions/TransactionService.java:94-95,194-211`). |

## Alur demo dan bukti uji

- Pakai checkout sebagai alur utama: Vue kirim pesanan ke `ApiController`, `TransactionService` menghitung ulang total melalui `PosRules` dan `DiscountPolicy`, lalu `CollectionsRepository` menyimpan transaksi ke SQLite. Bandingkan kupon persen dan nominal tanpa menumpuk diskon. Tunjukkan respons `400` untuk uang tunai kurang.
- `backend/src/test/java/id/wartin/pos/rules/PosRulesParityTest.java:88-108,124-139` menguji hasil hitung terhadap vektor JavaScript, termasuk promo persen dan nominal. `backend/src/test/java/id/wartin/pos/ServerBehaviourTest.java:84-131,140-152` menguji login, checkout, struk, pengaturan, dan penolakan data produk dengan ID ganda lewat HTTP.
- Untuk memeriksa build, jalankan `mvn -f backend/pom.xml clean verify` dari root jika Maven tersedia. Gunakan hasil aktual; jangan mengklaim tes lulus jika tidak dijalankan.

Ekspor PDF memakai alat yang tersedia. Pastikan semua teks dapat disalin, lokasi kode tidak terpotong, dan file PDF dapat dibuka. Berikan lokasi file akhir.
