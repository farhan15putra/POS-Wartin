package id.wartin.pos.db;

import com.fasterxml.jackson.databind.ObjectMapper;
import id.wartin.pos.auth.PasswordHasher;
import id.wartin.pos.settings.DefaultSettings;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * A port of server/seed.js: the same products, categories, discounts, ingredients, incoming
 * goods, opname session, demo transactions and the four default accounts. Runs only when the
 * products table is empty, matching {@code if (count === 0) seedDatabase(db)} in db.js.
 */
@Component
public class DatabaseSeeder {

    /** Default password for the seeded accounts, the same demo password the old backend used. */
    public static final String DEFAULT_PASSWORD = "wartin123";

    private static final ObjectMapper JSON = new ObjectMapper();

    private record SeedProduct(int id, String sku, String name, String category, int price, int promo,
                               int available, int stock, String image, List<Map<String, Object>> groups) {}

    private final JdbcTemplate jdbc;
    private final PasswordHasher hasher;

    public DatabaseSeeder(JdbcTemplate jdbc, PasswordHasher hasher) {
        this.jdbc = jdbc;
        this.hasher = hasher;
    }

    private static Map<String, Object> option(String id, String name, double extraPrice, boolean isDefault) {
        Map<String, Object> option = new LinkedHashMap<>();
        option.put("id", id);
        option.put("name", name);
        option.put("extraPrice", (long) extraPrice);
        option.put("isDefault", isDefault);
        return option;
    }

    private static Map<String, Object> option(String id, String name) {
        return option(id, name, 0, false);
    }

    private static Map<String, Object> group(String id, String name, String type, boolean required, List<Map<String, Object>> options) {
        Map<String, Object> group = new LinkedHashMap<>();
        group.put("id", id);
        group.put("name", name);
        group.put("type", type);
        group.put("required", required);
        group.put("options", options);
        return group;
    }

    private static List<SeedProduct> products() {
        List<SeedProduct> list = new ArrayList<>();
        list.add(new SeedProduct(1, "MKN-001", "Nasi Goreng Spesial", "makanan", 28000, 0, 1, 12,
            "/menu-nasigorengspesial.webp", List.of(
            group("pedas", "Level Pedas", "single", true, List.of(
                option("tidak", "Tidak pedas", 0, true), option("sedang", "Sedang"), option("pedas", "Pedas"))),
            group("telur", "Telur", "single", true, List.of(
                option("ceplok", "Ceplok", 0, true), option("dadar", "Dadar"), option("tanpa", "Tanpa telur"))),
            group("addon", "Add-on", "multi", false, List.of(
                option("telur_extra", "Telur extra", 4000, false), option("sosis", "Sosis", 5000, false), option("kerupuk", "Kerupuk", 2000, false))))));
        list.add(new SeedProduct(2, "MKN-002", "Bakso Campur Urat", "makanan", 26000, 0, 1, 10,
            "https://images.unsplash.com/photo-1547592180-85f173990554?auto=format&fit=crop&w=600&q=80", List.of(
            group("pedas", "Level Pedas", "single", true, List.of(
                option("tidak", "Tidak pedas", 0, true), option("sedang", "Sedang"), option("pedas", "Pedas"))),
            group("isian", "Isian Mie", "single", true, List.of(
                option("campur", "Campur", 0, true), option("bihun", "Bihun"), option("mie_kuning", "Mie kuning"))),
            group("addon", "Add-on", "multi", false, List.of(
                option("bakso_extra", "Bakso extra", 6000, false), option("pangsit", "Pangsit", 4000, false))))));
        list.add(new SeedProduct(3, "MKN-003", "Mie Goreng Telur", "makanan", 20000, 0, 1, 14,
            "https://images.unsplash.com/photo-1603133872878-684f208fb84b?auto=format&fit=crop&w=600&q=80", List.of(
            group("pedas", "Level Pedas", "single", true, List.of(
                option("tidak", "Tidak pedas", 0, true), option("sedang", "Sedang"), option("pedas", "Pedas"))),
            group("addon", "Add-on", "multi", false, List.of(
                option("telur_extra", "Telur extra", 4000, false), option("sosis", "Sosis", 5000, false))))));
        list.add(new SeedProduct(4, "CML-001", "Roti Bakar Coklat Keju", "camilan", 22000, 0, 0, 0,
            "https://images.unsplash.com/photo-1601050690597-df0568f70950?auto=format&fit=crop&w=600&q=80", List.of(
            group("addon", "Add-on", "multi", false, List.of(
                option("keju_extra", "Keju extra", 4000, false), option("skm", "Susu kental manis", 2000, false),
                option("meses", "Meses", 2000, false), option("es_krim", "Es krim", 6000, false))))));
        list.add(new SeedProduct(5, "CML-002", "Keripik Kentang", "camilan", 10000, 0, 1, 30,
            "https://images.unsplash.com/photo-1599490659213-e2b9527bd087?auto=format&fit=crop&w=600&q=80", List.of(
            group("rasa", "Rasa", "single", true, List.of(
                option("original", "Original", 0, true), option("bbq", "BBQ"), option("balado", "Balado"))))));
        list.add(new SeedProduct(6, "KOP-001", "Kopi Susu Gula Aren", "minuman", 18000, 15, 1, 20,
            "https://images.unsplash.com/photo-1461023058943-07fcbe16d735?auto=format&fit=crop&w=600&q=80", List.of(
            group("suhu", "Suhu", "single", true, List.of(
                option("ice", "Ice", 0, true), option("hot", "Hot"))),
            group("gula", "Gula", "single", true, List.of(
                option("normal", "Normal", 0, true), option("less_sugar", "Less sugar"), option("no_sugar", "No sugar"))),
            group("addon", "Add-on", "multi", false, List.of(
                option("shot", "Shot espresso", 5000, false))))));
        list.add(new SeedProduct(7, "MNM-001", "Teh Panas", "minuman", 6000, 0, 1, 25,
            "https://images.unsplash.com/photo-1544787219-7f47ccb76574?auto=format&fit=crop&w=600&q=80", List.of(
            group("rasa", "Rasa", "single", true, List.of(
                option("manis", "Manis", 0, true), option("tawar", "Tawar"), option("less_sugar", "Less sugar"))))));
        list.add(new SeedProduct(8, "MNM-002", "Es Teh", "minuman", 8000, 0, 1, 25,
            "https://images.unsplash.com/photo-1556679343-c7306c1976bc?auto=format&fit=crop&w=600&q=80", List.of(
            group("rasa", "Rasa", "single", true, List.of(
                option("manis", "Manis", 0, true), option("tawar", "Tawar"), option("less_sugar", "Less sugar"))),
            group("es", "Es", "single", true, List.of(
                option("normal", "Normal", 0, true), option("less_ice", "Less ice"), option("tanpa_es", "Tanpa es"))),
            group("ukuran", "Ukuran", "single", true, List.of(
                option("regular", "Regular", 0, true), option("jumbo", "Jumbo", 4000, false))))));
        list.add(new SeedProduct(9, "MNM-003", "Matcha Latte", "minuman", 24000, 0, 1, 15,
            "https://images.unsplash.com/photo-1515823064-d6e0c04616a7?auto=format&fit=crop&w=600&q=80", List.of(
            group("ukuran", "Ukuran", "single", true, List.of(
                option("regular", "Regular", 0, true), option("large", "Large", 3000, false))),
            group("suhu", "Suhu", "single", true, List.of(
                option("ice", "Ice", 0, true), option("hot", "Hot"))),
            group("gula", "Gula", "single", true, List.of(
                option("normal", "Normal", 0, true), option("less_sugar", "Less sugar"), option("no_sugar", "No sugar"))),
            group("topping", "Topping", "multi", false, List.of(
                option("boba", "Boba", 5000, false), option("pudding", "Pudding", 4000, false))))));
        list.add(new SeedProduct(10, "MNM-004", "Air Mineral", "minuman", 5000, 0, 1, 50,
            "https://images.unsplash.com/photo-1523362628745-0c100150b504?auto=format&fit=crop&w=600&q=80", List.of()));
        return list;
    }

    private static final String[][] CATEGORIES = {
        {"semua", "Semua Menu", "apps"},
        {"makanan", "Makanan", "dinner_dining"},
        {"minuman", "Minuman", "coffee"},
        {"camilan", "Camilan", "bakery_dining"},
    };

    private static final Object[][] DISCOUNTS = {
        {1, "PROMO15", "Promo Kopi Sore", "percent", 15, "Kopi Susu Gula Aren", 0, 1, "Sepanjang waktu", 42},
        {2, "HEMAT5K", "Potongan Rp 5.000", "amount", 5000, "Semua Menu", 30000, 1, "Sepanjang waktu", 118},
        {3, "PAKETDUO", "Paket Duo Minuman", "percent", 20, "Minuman", 0, 0, "Sepanjang waktu", 205},
    };

    private static final Object[][] INGREDIENTS = {
        {1, "BHK-001", "Biji Kopi Arabika Gayo", "Kopi", "Kg", 1.2, 3, "menipis", "08 Nov 2026", "09:30"},
        {2, "BHK-008", "Susu Fresh Milk UHT", "Dairy", "Liter", 4, 12, "menipis", "08 Nov 2026", "10:15"},
        {3, "BHK-012", "Gula Aren Cair Organik", "Sirup & Pemanis", "Liter", 0.8, 2.5, "menipis", "07 Nov 2026", "17:00"},
        {4, "BHK-019", "Teh Melati Premium", "Teh", "Gram", 0, 500, "habis", "08 Nov 2026", "08:00"},
        {5, "BHK-024", "Cup Plastik 16oz + Tutup", "Kemasan", "Pcs", 45, 100, "menipis", "03 Nov 2026", "11:20"},
        {6, "BHK-031", "Beras Pandan Wangi", "Bahan Makanan", "Kg", 28, 10, "aman", "07 Nov 2026", "14:00"},
        {7, "BHK-015", "Sirup Karamel 750ml", "Sirup & Pemanis", "Botol", 8, 3, "aman", "02 Nov 2026", "16:45"},
        {8, "BHK-026", "Roti Tawar Gandum", "Bakery", "Pack", 15, 5, "aman", "08 Nov 2026", "07:00"},
    };

    private static final Object[][] INCOMING = {
        {"GRN-0081", "05 Nov 2026", "CV Kopi Nusantara", 3, 2450000, "Diterima", "INV-2026-1105"},
        {"GRN-0080", "04 Nov 2026", "PT Dairy Segar", 2, 1180000, "Diterima", "INV-2026-1104"},
        {"GRN-0079", "03 Nov 2026", "Toko Kemasan Jaya", 4, 860000, "Menunggu", "INV-2026-1103"},
        {"GRN-0078", "02 Nov 2026", "Bahan Pokok Makmur", 5, 3120000, "Diterima", "INV-2026-1102"},
        {"GRN-0077", "01 Nov 2026", "CV Kopi Nusantara", 2, 1740000, "Diterima", "INV-2026-1101"},
    };

    private static final Object[][] OPNAME_ROWS = {
        {1, "BHK-001", "Biji Kopi Arabika Gayo", "Kg", 1.2, 1.2, ""},
        {2, "BHK-008", "Susu Fresh Milk UHT", "Liter", 4, 3.5, "Sebagian bocor"},
        {3, "BHK-012", "Gula Aren Cair Organik", "Liter", 0.8, 0.8, ""},
        {4, "BHK-019", "Teh Melati Premium", "Gram", 0, 0, ""},
        {5, "BHK-024", "Cup Plastik 16oz + Tutup", "Pcs", 45, 43, "2 rusak"},
        {6, "BHK-031", "Beras Pandan Wangi", "Kg", 28, 28, ""},
    };

    private static final Object[][] TRANSACTIONS = {
        {"TRX-0042", "05 Nov 2026", "14:22", "Meja 04", "Siti Rahma", "Tunai", 4, 86000, "Lunas"},
        {"TRX-0041", "05 Nov 2026", "14:05", "Take away", "Siti Rahma", "QRIS", 2, 42000, "Belum Lunas"},
        {"TRX-0040", "05 Nov 2026", "13:48", "Meja 02", "Budi Santoso", "Transfer", 6, 152000, "Lunas"},
        {"TRX-0039", "05 Nov 2026", "13:30", "Meja 07", "Siti Rahma", "Tunai", 3, 64000, "Dibatalkan"},
        {"TRX-0038", "05 Nov 2026", "13:12", "Meja 01", "Budi Santoso", "QRIS", 5, 98000, "Lunas"},
        {"TRX-0037", "05 Nov 2026", "12:55", "Take away", "Siti Rahma", "Tunai", 1, 18000, "Belum Lunas"},
        {"TRX-0036", "05 Nov 2026", "12:40", "Meja 05", "Budi Santoso", "Tunai", 8, 214000, "Lunas"},
        {"TRX-0035", "05 Nov 2026", "12:20", "Meja 03", "Siti Rahma", "QRIS", 2, 46000, "Lunas"},
    };

    private static final String[][] USERS = {
        {"owner", "Owner", "owner", "Owner", "OW", "Terminal Owner"},
        {"admin", "Admin", "admin", "Admin", "AD", "Terminal Admin"},
        {"kasir", "Kasir", "kasir", "Kasir", "KS", "Terminal Kasir"},
        {"staf-gudang", "Staf Gudang", "staf-gudang", "Staf Gudang", "SG", "Terminal Gudang"},
    };

    @Transactional
    public void seed() {
        String now = id.wartin.pos.rules.WartinDates.isoInstant(Instant.now());

        List<SeedProduct> products = products();
        for (int index = 0; index < products.size(); index++) {
            SeedProduct product = products.get(index);
            jdbc.update("INSERT INTO products (id, sku, name, category, price, promo_percent, available, stock, image, groups_json, sort_order) "
                    + "VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                product.id(), product.sku(), product.name(), product.category(), product.price(),
                product.promo(), product.available(), product.stock(), product.image(),
                writeJson(product.groups()), index);
        }

        for (int index = 0; index < CATEGORIES.length; index++) {
            String[] category = CATEGORIES[index];
            jdbc.update("INSERT INTO categories (id,label,icon,sort_order) VALUES (?,?,?,?)",
                category[0], category[1], category[2], index);
        }

        for (int index = 0; index < DISCOUNTS.length; index++) {
            Object[] discount = DISCOUNTS[index];
            jdbc.update("INSERT INTO discounts (id,code,name,type,value,scope,min_amount,active,period,usage,sort_order) "
                    + "VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                discount[0], discount[1], discount[2], discount[3], discount[4], discount[5],
                discount[6], discount[7], discount[8], discount[9], index);
        }

        for (int index = 0; index < INGREDIENTS.length; index++) {
            Object[] ingredient = INGREDIENTS[index];
            jdbc.update("INSERT INTO ingredients (id,code,name,category,unit,stock,min_stock,status,updated,updated_time,sort_order) "
                    + "VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                ingredient[0], ingredient[1], ingredient[2], ingredient[3], ingredient[4], ingredient[5],
                ingredient[6], ingredient[7], ingredient[8], ingredient[9], index);
        }

        for (int index = 0; index < INCOMING.length; index++) {
            Object[] goods = INCOMING[index];
            jdbc.update("INSERT INTO incoming (id,date,supplier,items,total,status,invoice,sort_order) VALUES (?,?,?,?,?,?,?,?)",
                goods[0], goods[1], goods[2], goods[3], goods[4], goods[5], goods[6], index);
        }

        jdbc.update("INSERT INTO opname_meta (id,code,officer,started) VALUES (1,?,?,?)",
            "OPN-2026-11-05", "Budi Santoso", "05 Nov 2026, 08:00");
        for (Object[] row : OPNAME_ROWS) {
            jdbc.update("INSERT INTO opname_rows (id,code,name,unit,system,physical,note) VALUES (?,?,?,?,?,?,?)",
                row[0], row[1], row[2], row[3], row[4], row[5], row[6]);
        }

        // Demo transactions: the total is split evenly across `items` lines, with the remainder
        // landing on the last line, which is what seed.js does.
        List<String> productNames = products.stream().map(SeedProduct::name).toList();
        for (Object[] transaction : TRANSACTIONS) {
            String id = (String) transaction[0];
            String date = (String) transaction[1];
            String time = (String) transaction[2];
            String orderLabel = (String) transaction[3];
            String cashier = (String) transaction[4];
            String method = (String) transaction[5];
            int itemCount = ((Number) transaction[6]).intValue();
            int total = ((Number) transaction[7]).intValue();
            String status = (String) transaction[8];

            int perItem = total / Math.max(1, itemCount);
            List<Map<String, Object>> items = new ArrayList<>();
            for (int index = 0; index < itemCount; index++) {
                int lineTotal = index == itemCount - 1 ? total - perItem * (itemCount - 1) : perItem;
                Map<String, Object> line = new LinkedHashMap<>();
                line.put("name", productNames.get(index % productNames.size()));
                line.put("qty", 1L);
                line.put("unit", (long) lineTotal);
                line.put("total", (long) lineTotal);
                line.put("summary", "");
                line.put("note", "");
                items.add(line);
            }

            Map<String, Object> receipt = new LinkedHashMap<>();
            receipt.put("code", "#" + id);
            receipt.put("orderLabel", orderLabel);
            receipt.put("cashier", cashier);
            receipt.put("date", date);
            receipt.put("time", time);
            receipt.put("items", items);
            receipt.put("subtotal", (long) total);
            receipt.put("discount", 0L);
            receipt.put("total", (long) total);
            receipt.put("method", method);
            receipt.put("methodLabel", method);
            receipt.put("cash", 0L);
            receipt.put("change", 0L);

            jdbc.update("INSERT INTO transactions (id,date,time,customer,cashier,method,items,total,status,receipt_json,created_at) "
                    + "VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                id, date, time, orderLabel, cashier, method, itemCount, total, status, writeJson(receipt), now);
        }

        // Default password is intentionally the same demo password as before. Change it after first
        // login with POST /api/change-password; it must not survive into production.
        for (String[] user : USERS) {
            PasswordHasher.Hashed hashed = hasher.hash(DEFAULT_PASSWORD);
            jdbc.update("INSERT INTO users (username,name,role,role_label,initials,terminal,salt,password_hash,active,created_at) "
                    + "VALUES (?,?,?,?,?,?,?,?,?,?)",
                user[0], user[1], user[2], user[3], user[4], user[5], hashed.salt(), hashed.hash(), 1, now);
        }

        for (Map.Entry<String, String> entry : DefaultSettings.values().entrySet()) {
            jdbc.update("INSERT INTO settings (key,value) VALUES (?,?)", entry.getKey(), entry.getValue());
        }

        jdbc.update("INSERT INTO meta (key,value) VALUES (?,?)", "seeded_at", now);
    }

    private static String writeJson(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("Gagal menulis JSON", e);
        }
    }
}
