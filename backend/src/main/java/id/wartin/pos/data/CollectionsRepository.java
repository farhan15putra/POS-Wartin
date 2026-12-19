package id.wartin.pos.data;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.BooleanNode;
import id.wartin.pos.rules.JsNumbers;
import id.wartin.pos.web.ApiException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class CollectionsRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public CollectionsRepository(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public List<Map<String, Object>> readProducts() {
        List<Map<String, Object>> products = rows("""
            SELECT id,sku,name,category,price,promo_percent AS promo,promo_percent AS promoPercent,
                   available,stock,image,groups_json FROM products ORDER BY sort_order,id
            """);
        for (Map<String, Object> product : products) {
            product.put("available", ((Number) product.get("available")).intValue() == 1);
            String groups = (String) product.remove("groups_json");
            try {
                product.put("groups", json.readTree(groups.isEmpty() ? "[]" : groups));
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("Data varian produk tidak valid.", e);
            }
        }
        return products;
    }

    public List<Map<String, Object>> readCategories() {
        return rows("SELECT id,label,icon FROM categories ORDER BY sort_order");
    }

    public List<Map<String, Object>> readDiscounts() {
        List<Map<String, Object>> discounts = rows("""
            SELECT id,code,name,type,value,scope,min_amount AS min,active,period,usage
            FROM discounts ORDER BY sort_order,id
            """);
        for (Map<String, Object> discount : discounts) {
            discount.put("active", ((Number) discount.get("active")).intValue() == 1);
        }
        return discounts;
    }

    public List<Map<String, Object>> readIngredients() {
        return rows("""
            SELECT id,code,name,category,unit,stock,min_stock AS min,status,updated,updated_time AS updatedTime
            FROM ingredients ORDER BY sort_order,id
            """);
    }

    public List<Map<String, Object>> readIncoming() {
        return rows("SELECT id,date,supplier,items,total,status,invoice FROM incoming ORDER BY sort_order,id");
    }

    public void writeProducts(List<JsonNode> items) {
        replace(items, "DELETE FROM products", """
            INSERT INTO products (id,sku,name,category,price,promo_percent,available,stock,image,groups_json,sort_order)
            VALUES (?,?,?,?,?,?,?,?,?,?,?)
            """, (item, index) -> new Object[]{numericId(item), text(item, "sku"), text(item, "name"),
            text(item, "category", "makanan"), number(item, "price"),
            number(item, item.hasNonNull("promo") ? "promo" : "promoPercent"),
            item.path("available").equals(BooleanNode.FALSE) ? 0 : 1,
            number(item, "stock"), text(item, "image"), groups(item), index});
    }

    public void writeCategories(List<JsonNode> items) {
        replace(items, "DELETE FROM categories", "INSERT INTO categories (id,label,icon,sort_order) VALUES (?,?,?,?)",
            (item, index) -> new Object[]{textId(item), text(item, "label"), text(item, "icon", "restaurant"), index});
    }

    public void writeDiscounts(List<JsonNode> items) {
        replace(items, "DELETE FROM discounts", """
            INSERT INTO discounts (id,code,name,type,value,scope,min_amount,active,period,usage,sort_order)
            VALUES (?,?,?,?,?,?,?,?,?,?,?)
            """, (item, index) -> new Object[]{numericId(item), text(item, "code"), text(item, "name"),
            text(item, "type", "percent"), number(item, "value"), text(item, "scope", "Semua Menu"), number(item, "min"),
            truthy(item.path("active")) ? 1 : 0, text(item, "period"), number(item, "usage"), index});
    }

    public void writeIngredients(List<JsonNode> items) {
        replace(items, "DELETE FROM ingredients", """
            INSERT INTO ingredients (id,code,name,category,unit,stock,min_stock,status,updated,updated_time,sort_order)
            VALUES (?,?,?,?,?,?,?,?,?,?,?)
            """, (item, index) -> new Object[]{numericId(item), text(item, "code"), text(item, "name"),
            text(item, "category"), text(item, "unit"), number(item, "stock"), number(item, "min"),
            text(item, "status", "aman"), text(item, "updated"), text(item, "updatedTime"), index});
    }

    public void writeIncoming(List<JsonNode> items) {
        replace(items, "DELETE FROM incoming", """
            INSERT INTO incoming (id,date,supplier,items,total,status,invoice,sort_order) VALUES (?,?,?,?,?,?,?,?)
            """, (item, index) -> new Object[]{textId(item), text(item, "date"), text(item, "supplier"),
            number(item, "items"), number(item, "total"), text(item, "status", "Diterima"), text(item, "invoice"), index});
    }

    public void writeOpnameRows(List<JsonNode> items) {
        replace(items, "DELETE FROM opname_rows", """
            INSERT INTO opname_rows (id,code,name,unit,system,physical,note) VALUES (?,?,?,?,?,?,?)
            """, (item, index) -> new Object[]{numericId(item), text(item, "code"), text(item, "name"),
            text(item, "unit"), number(item, "system"), number(item, "physical"), text(item, "note")});
    }

    private void replace(List<JsonNode> items, String deleteSql, String insertSql,
                         BiFunction<JsonNode, Integer, Object[]> parameters) {
        List<Object[]> batch = new ArrayList<>(items.size());
        var ids = new HashSet<Object>();
        for (JsonNode item : items) {
            if (!item.isObject()) throw new ApiException(400, "Format item tidak valid.");
            Object[] row = parameters.apply(item, batch.size());
            if (!ids.add(row[0])) throw new ApiException(400, "ID item tidak boleh ganda.");
            batch.add(row);
        }
        jdbc.update(deleteSql);
        if (!batch.isEmpty()) jdbc.batchUpdate(insertSql, batch);
    }

    public void setProductAvailability(long id, boolean available) {
        jdbc.update("UPDATE products SET available = ? WHERE id = ?", available ? 1 : 0, id);
    }

    public Map<String, Object> readOpnameMeta() {
        return first("SELECT code,officer,started FROM opname_meta WHERE id = 1");
    }

    public List<Map<String, Object>> readOpnameRows() {
        return rows("SELECT id,code,name,unit,system,physical,note FROM opname_rows ORDER BY id");
    }

    public List<Map<String, Object>> readSettings() {
        return rows("SELECT key,value FROM settings");
    }

    public void writeSettings(Map<String, String> settings) {
        jdbc.batchUpdate("INSERT INTO settings (key,value) VALUES (?,?) ON CONFLICT(key) DO UPDATE SET value = excluded.value",
            settings.entrySet().stream().map(entry -> new Object[]{entry.getKey(), entry.getValue()}).toList());
    }

    public String readMeta(String key) {
        Map<String, Object> row = first("SELECT value FROM meta WHERE key = ?", key);
        return row == null ? null : (String) row.get("value");
    }

    public void upsertMeta(String key, String value) {
        jdbc.update("INSERT INTO meta (key,value) VALUES (?,?) ON CONFLICT(key) DO UPDATE SET value = excluded.value", key, value);
    }

    public List<String> transactionIds() {
        return jdbc.queryForList("SELECT id FROM transactions", String.class);
    }

    public List<Map<String, Object>> recentTransactions(int limit) {
        return rows("SELECT id,time,date,customer,cashier,method,items,total,status FROM transactions ORDER BY id DESC LIMIT ?", limit);
    }

    public Map<String, Object> findTransaction(String id) {
        return first("SELECT * FROM transactions WHERE id = ?", id);
    }

    public void insertTransaction(String id, String date, String time, String customer, String cashier,
                                  String method, int items, long total, String status, String receipt, String createdAt) {
        jdbc.update("""
            INSERT INTO transactions (id,date,time,customer,cashier,method,items,total,status,receipt_json,created_at)
            VALUES (?,?,?,?,?,?,?,?,?,?,?)
            """, id, date, time, customer, cashier, method, items, total, status, receipt, createdAt);
    }

    public void setTransactionStatus(String id, String status) {
        jdbc.update("UPDATE transactions SET status = ? WHERE id = ?", status, id);
    }

    public List<Map<String, Object>> readFinanceRows() {
        return rows("SELECT date,total,status FROM transactions");
    }

    public List<Map<String, Object>> readIncomingFinanceRows() {
        return rows("SELECT date,total,status FROM incoming");
    }

    public Map<String, Object> findActiveUserById(long id) {
        return first("SELECT * FROM users WHERE id = ? AND active = 1", id);
    }

    public Map<String, Object> findUserByUsernameLower(String username) {
        return first("SELECT * FROM users WHERE lower(username) = ?", username);
    }

    public Map<String, Object> findUserRow(long id) {
        return first("SELECT * FROM users WHERE id = ?", id);
    }

    public List<Map<String, Object>> users() {
        List<Map<String, Object>> users = rows("""
            SELECT id,username,name,role,role_label AS roleLabel,initials,terminal,active FROM users ORDER BY id
            """);
        for (Map<String, Object> user : users) {
            user.put("active", ((Number) user.get("active")).intValue() != 0);
        }
        return users;
    }

    public List<Map<String, Object>> activeOwners() {
        return rows("SELECT id FROM users WHERE role = 'owner' AND active = 1");
    }

    public boolean usernameExists(String username) {
        return first("SELECT id FROM users WHERE lower(username) = ?", username) != null;
    }

    public void insertUser(String username, String name, String role, String label, String initials, String terminal,
                           String salt, String hash, String createdAt) {
        jdbc.update("""
            INSERT INTO users (username,name,role,role_label,initials,terminal,salt,password_hash,created_at)
            VALUES (?,?,?,?,?,?,?,?,?)
            """, username, name, role, label, initials, terminal, salt, hash, createdAt);
    }

    public void updateUser(long id, String name, String role, String label, String initials, String terminal, boolean active) {
        jdbc.update("UPDATE users SET name = ?, role = ?, role_label = ?, initials = ?, terminal = ?, active = ? WHERE id = ?",
            name, role, label, initials, terminal, active ? 1 : 0, id);
    }

    public void updateUserPassword(long id, String salt, String hash) {
        jdbc.update("UPDATE users SET salt = ?, password_hash = ? WHERE id = ?", salt, hash, id);
    }

    public void setUserActive(long id, boolean active) {
        jdbc.update("UPDATE users SET active = ? WHERE id = ?", active ? 1 : 0, id);
    }

    private Map<String, Object> first(String sql, Object... args) {
        return rows(sql, args).stream().findFirst().orElse(null);
    }

    private List<Map<String, Object>> rows(String sql, Object... args) {
        return jdbc.query(sql, (result, rowNumber) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            var columns = result.getMetaData();
            for (int i = 1; i <= columns.getColumnCount(); i++) {
                Object value = result.getObject(i);
                row.put(columns.getColumnLabel(i), value instanceof Number number ? JsNumbers.of(number) : value);
            }
            return row;
        }, args);
    }

    public static String text(JsonNode item, String field) {
        return text(item, field, "");
    }

    private static String text(JsonNode item, String field, String fallback) {
        JsonNode value = item.path(field);
        return truthy(value) ? value.asText() : fallback;
    }

    private static Number number(JsonNode item, String field) {
        JsonNode value = item.path(field);
        return JsNumbers.orZero(value.isBoolean() ? value.booleanValue() : value.asText());
    }

    private static long numericId(JsonNode item) {
        try {
            return Long.parseLong(textId(item));
        } catch (NumberFormatException e) {
            throw new ApiException(400, "ID item harus bilangan bulat.");
        }
    }

    private static String textId(JsonNode item) {
        JsonNode id = item.path("id");
        if (!(id.isTextual() || id.isIntegralNumber()) || id.asText().isBlank()) {
            throw new ApiException(400, "ID item wajib diisi.");
        }
        return id.asText();
    }

    private static String groups(JsonNode item) {
        if (!item.hasNonNull("groups")) return "[]";
        JsonNode groups = item.get("groups");
        if (!groups.isArray()) throw new ApiException(400, "Format varian produk tidak valid.");
        return groups.toString();
    }

    private static boolean truthy(JsonNode value) {
        if (value.isBoolean()) return value.booleanValue();
        if (value.isNumber()) return value.doubleValue() != 0;
        return !value.isMissingNode() && !value.isNull() && (!value.isTextual() || !value.textValue().isEmpty());
    }
}
