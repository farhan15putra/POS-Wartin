package id.wartin.pos.transactions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import id.wartin.pos.data.CollectionsRepository;
import id.wartin.pos.rules.JsNumbers;
import id.wartin.pos.rules.PosModels;
import id.wartin.pos.rules.PosModels.Ingredient;
import id.wartin.pos.rules.PosModels.Line;
import id.wartin.pos.rules.PosModels.Product;
import id.wartin.pos.rules.PosModels.Promo;
import id.wartin.pos.rules.PosRules;
import id.wartin.pos.rules.WartinDates;
import id.wartin.pos.web.ApiException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * POST /api/transactions and the receipt endpoints.
 *
 * <p>The client's totals are never trusted: products are re-read, availability is re-checked,
 * variants are re-validated against the product definition, and the order is re-priced with
 * {@link PosRules}. Every rejection message is the literal string the Node backend returned,
 * because the frontend shows {@code payload.error} verbatim.
 */
@Service
public class TransactionService {

    private final CollectionsRepository repo;
    private final ObjectMapper mapper = new ObjectMapper();

    public TransactionService(CollectionsRepository repo) {
        this.repo = repo;
    }

    private static Promo toPromo(Map<String, Object> row) {
        return new Promo(
            intOf(row.get("id")),
            (String) row.get("code"),
            (String) row.get("name"),
            (String) row.get("type"),
            doubleOf(row.get("value")),
            (String) row.get("scope"),
            doubleOf(row.get("min")),
            Boolean.TRUE.equals(row.get("active")),
            (String) row.get("period"),
            doubleOf(row.get("usage")));
    }

    private static Integer intOf(Object value) {
        return value == null ? null : ((Number) JsNumbers.of(value)).intValue();
    }

    private static Double doubleOf(Object value) {
        return value == null ? null : JsNumbers.toDouble(value);
    }

    private static Product toProduct(Map<String, Object> row) {
        try {
            return new ObjectMapper().convertValue(row, Product.class);
        } catch (Exception e) {
            throw new IllegalStateException("Baris produk tidak terbaca", e);
        }
    }

    private static List<Ingredient> toIngredients(List<Map<String, Object>> rows) {
        List<Ingredient> list = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            list.add(new Ingredient(
                intOf(row.get("id")),
                (String) row.get("code"),
                (String) row.get("name"),
                (String) row.get("category"),
                (String) row.get("unit"),
                doubleOf(row.get("stock")),
                doubleOf(row.get("min")),
                (String) row.get("status"),
                (String) row.get("updated"),
                (String) row.get("updatedTime")));
        }
        return list;
    }

    /** The validated lines plus the totals, shared by the create path. */
    private record Prepared(List<Line> lines, List<JsonNode> items, PosModels.Totals totals, Promo promo) {}

    @Transactional
    public Map<String, Object> create(JsonNode receipt, Map<String, Object> actor, Instant now) {
        JsonNode items = receipt.get("items");
        String method = CollectionsRepository.text(receipt, "method");
        if (items == null || !items.isArray() || items.isEmpty()
            || !(method.equals("cash") || method.equals("qris") || method.equals("transfer"))) {
            throw new ApiException(400, "Pesanan atau metode pembayaran tidak valid.");
        }

        List<Map<String, Object>> productRows = repo.readProducts();
        List<Product> products = new ArrayList<>();
        for (Map<String, Object> row : productRows) products.add(toProduct(row));
        List<Ingredient> ingredients = toIngredients(repo.readIngredients());

        List<Line> lines = new ArrayList<>();
        List<JsonNode> validated = new ArrayList<>();
        for (JsonNode item : items) {
            Product product = findByProductId(products, item);
            if (!PosRules.productAvailable(product, ingredients)) {
                String name = product == null || product.name() == null ? "Menu" : product.name();
                throw new ApiException(400, name + " tidak tersedia.");
            }
            JsonNode qtyNode = item.get("qty");
            boolean qtyIsInteger = qtyNode != null && qtyNode.isIntegralNumber();
            double qty = qtyNode == null ? 0 : qtyNode.asDouble();
            if (!qtyIsInteger || qty <= 0) {
                throw new ApiException(400, "Jumlah item tidak valid.");
            }

            double extra = 0;
            for (PosModels.Group group : product.groupsOrEmpty()) {
                JsonNode selections = item.path("selections");
                JsonNode selected = selections.has(group.id()) ? selections.get(group.id()) : null;
                if (selected == null || selected.isNull()) {
                    // Default to the group's isDefault options, exactly like the JS fallback.
                    List<String> defaults = new ArrayList<>();
                    for (PosModels.Option option : group.optionsOrEmpty()) {
                        if (Boolean.TRUE.equals(option.isDefault())) defaults.add(option.id());
                    }
                    selected = mapper.valueToTree(defaults);
                }

                List<String> ids = new ArrayList<>();
                if (selected.isArray()) {
                    for (JsonNode id : selected) ids.add(asJsString(id));
                } else {
                    ids.add(asJsString(selected));
                }

                Set<String> unique = new LinkedHashSet<>(ids);
                boolean invalid = (group.requiredFlag() && ids.isEmpty())
                    || ("single".equals(group.type()) && ids.size() > 1)
                    || unique.size() != ids.size()
                    || ids.stream().anyMatch(id -> group.optionsOrEmpty().stream().noneMatch(o -> o.id().equals(id)));
                if (invalid) throw new ApiException(400, "Pilihan varian tidak valid.");

                for (PosModels.Option option : group.optionsOrEmpty()) {
                    if (ids.contains(option.id())) {
                        extra += option.extraPrice() == null ? 0 : option.extraPrice();
                    }
                }
            }

            double clientExtra = item.has("extra") ? item.get("extra").asDouble(0) : 0;
            if (extra != clientExtra) {
                throw new ApiException(400, "Harga tambahan berubah. Pilih ulang varian menu.");
            }
            lines.add(Line.of(product, qty, extra));
            validated.add(item);
        }

        String promoCode = CollectionsRepository.text(receipt, "promoCode");
        Promo promo = null;
        if (!promoCode.isEmpty()) {
            for (Map<String, Object> row : repo.readDiscounts()) {
                Map<String, Object> candidate = row;
                if (promoCode.equals(candidate.get("code"))) {
                    promo = toPromo(candidate);
                    break;
                }
            }
            if (!PosRules.isPromoActive(promo) || PosRules.orderTotals(lines, null).menuTotal() < doubleOf(promo.min())) {
                throw new ApiException(400, "Promo tidak aktif atau minimum belanja belum terpenuhi.");
            }
        }

        PosModels.Totals totals = PosRules.orderTotals(lines, promo);

        double clientTotal = numberOrZero(receipt.get("total"));
        double clientSubtotal = numberOrZero(receipt.get("subtotal"));
        double clientDiscount = numberOrZero(receipt.get("discount"));
        if (totals.total() != clientTotal || totals.subtotal() != clientSubtotal || totals.discount() != clientDiscount) {
            throw new ApiException(400, "Harga berubah. Periksa pesanan sebelum membayar kembali.");
        }

        double cash = numberOrZero(receipt.get("cash"));
        if (method.equals("cash") && (!isFinite(receipt.get("cash")) || cash < totals.total())) {
            throw new ApiException(400, "Uang diterima kurang dari total pembayaran.");
        }

        // Number allocation happens inside the transaction so concurrent posts cannot collide.
        int next = PosRules.nextTransactionNumber(repo.transactionIds());
        String id = String.format(java.util.Locale.ROOT, "TRX-%04d", next);
        String date = WartinDates.formatDate(now);
        String time = WartinDates.formatTime(now);

        Map<String, Object> stored = buildStoredReceipt(receipt, items, lines, actor, promoCode, date, time, id, method);

        int itemCount = 0;
        for (JsonNode item : items) itemCount += item.get("qty").asInt();
        long total = Math.round(totals.total());

        repo.insertTransaction(id, date, time,
            String.valueOf(stored.get("orderLabel") == null ? "" : stored.get("orderLabel")),
            String.valueOf(stored.get("cashier") == null ? "" : stored.get("cashier")),
            String.valueOf(stored.get("methodLabel") == null ? method : stored.get("methodLabel")),
            itemCount, total, "Lunas", writeJson(stored), WartinDates.isoInstant(now));
        repo.upsertMeta("order_number", String.valueOf(next + 1));

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", id);
        response.put("code", "#" + id);
        response.put("promoCode", promoCode);
        return response;
    }

    /**
     * Rebuilds the receipt the way app.js does before storing it: the server's own names, prices,
     * line totals and the item-level discount, plus the promo split and change.
     */
    private Map<String, Object> buildStoredReceipt(JsonNode receipt, JsonNode items, List<Line> lines,
                                                   Map<String, Object> actor, String promoCode,
                                                   String date, String time, String id, String method) {
        Map<String, Object> stored = new LinkedHashMap<>();
        stored.put("items", null); // filled below, keeps key order readable
        List<Map<String, Object>> storedItems = new ArrayList<>();
        for (int index = 0; index < items.size(); index++) {
            JsonNode item = items.get(index);
            Line line = lines.get(index);
            double unit = PosRules.basePrice(line) + line.extra();
            double originalUnit = line.price() + line.extra();
            double originalTotal = originalUnit * line.qty();
            double total = PosRules.lineTotal(line);

            Map<String, Object> row = new LinkedHashMap<>();
            for (java.util.Iterator<Map.Entry<String, JsonNode>> it = item.fields(); it.hasNext(); ) {
                Map.Entry<String, JsonNode> entry = it.next();
                row.put(entry.getKey(), rawValue(entry.getValue()));
            }
            row.put("name", line.name());
            row.put("unit", JsNumbers.of(unit));
            row.put("originalUnit", JsNumbers.of(originalUnit));
            row.put("originalTotal", JsNumbers.of(originalTotal));
            row.put("total", JsNumbers.of(total));
            row.put("itemDiscount", JsNumbers.of(originalTotal - total));
            storedItems.add(row);
        }

        PosModels.Totals totals = PosRules.orderTotals(lines, findPromo(promoCode));
        Map<String, Object> payload = new LinkedHashMap<>();
        for (java.util.Iterator<Map.Entry<String, JsonNode>> it = receipt.fields(); it.hasNext(); ) {
            Map.Entry<String, JsonNode> entry = it.next();
            if (entry.getKey().equals("items")) continue;
            payload.put(entry.getKey(), rawValue(entry.getValue()));
        }
        payload.put("code", "#" + id);
        payload.put("date", date);
        payload.put("time", time + " WIB");
        payload.put("cashier", actor.get("name"));
        payload.put("items", storedItems);
        payload.put("menuDiscount", JsNumbers.of(totals.menuDiscount()));
        payload.put("promoDiscount", JsNumbers.of(totals.promoDiscount()));
        payload.put("change", JsNumbers.of(method.equals("cash") ? numberOrZero(receipt.get("cash")) - totals.total() : 0));
        return payload;
    }

    private Promo findPromo(String promoCode) {
        if (promoCode.isEmpty()) return null;
        for (Map<String, Object> row : repo.readDiscounts()) {
            if (promoCode.equals(row.get("code"))) return toPromo(row);
        }
        return null;
    }

    private static Object rawValue(JsonNode node) {
        if (node == null || node.isNull()) return null;
        if (node.isNumber()) return JsNumbers.of(node.doubleValue());
        if (node.isBoolean()) return node.booleanValue();
        if (node.isTextual()) return node.asText();
        try {
            return new ObjectMapper().convertValue(node, Object.class);
        } catch (Exception e) {
            return node.toString();
        }
    }

    private static Product findByProductId(List<Product> products, JsonNode item) {
        Integer id = item.has("id") && item.get("id").isNumber() ? item.get("id").asInt() : null;
        for (Product product : products) {
            if (product.id() != null && product.id().equals(id)) return product;
        }
        return null;
    }

    /** JS String() of a JSON scalar; used for variant option ids. */
    private static String asJsString(JsonNode node) {
        if (node == null || node.isNull()) return "null";
        if (node.isTextual()) return node.asText();
        if (node.isNumber()) return JsNumbers.of(node.doubleValue()).toString();
        if (node.isBoolean()) return node.booleanValue() ? "true" : "false";
        return node.toString();
    }

    private static boolean isFinite(JsonNode node) {
        if (node == null || node.isNull()) return false;
        if (!node.isNumber()) return false;
        double value = node.asDouble();
        return Double.isFinite(value);
    }

    private static double numberOrZero(JsonNode node) {
        if (node == null || node.isNull()) return 0;
        if (node.isNumber()) return node.asDouble();
        if (node.isBoolean()) return node.booleanValue() ? 1 : 0;
        if (node.isTextual()) {
            try {
                return Double.parseDouble(node.asText().trim());
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return 0;
    }

    private String writeJson(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("Gagal menulis JSON", e);
        }
    }

    // ------------------------------------------------------------------ receipts

    /** receiptOf() in app.js: stored JSON when it has an items array, else the summary fallback. */
    public Map<String, Object> receiptOf(String id) {
        Map<String, Object> row = repo.findTransaction(id);
        if (row == null) return null;
        Object receipt = null;
        try {
            receipt = mapper.readValue((String) row.get("receipt_json"), Object.class);
        } catch (Exception e) {
            receipt = null;
        }
        if (receipt instanceof Map<?, ?> map && map.get("items") instanceof List<?>) {
            Map<String, Object> result = new LinkedHashMap<>();
            map.forEach((key, value) -> result.put(String.valueOf(key), value));
            result.put("status", row.get("status"));
            return (Map<String, Object>) normalise(result);
        }
        return summaryOf(row);
    }

    private Map<String, Object> summaryOf(Map<String, Object> row) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("code", "#" + row.get("id"));
        summary.put("date", row.get("date"));
        summary.put("time", row.get("time"));
        summary.put("orderLabel", row.get("customer"));
        summary.put("cashier", row.get("cashier"));
        summary.put("items", List.of());
        summary.put("subtotal", JsNumbers.of(row.get("total")));
        summary.put("discount", 0L);
        summary.put("total", JsNumbers.of(row.get("total")));
        summary.put("method", row.get("method"));
        summary.put("methodLabel", row.get("method"));
        summary.put("cash", 0L);
        summary.put("change", 0L);
        summary.put("summaryOnly", true);
        summary.put("status", row.get("status"));
        return summary;
    }

    /** Re-shapes numbers parsed out of JSON so 15300.0 prints as 15300. */
    @SuppressWarnings("unchecked")
    private Object normalise(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            map.forEach((key, item) -> out.put(String.valueOf(key), normalise(item)));
            return out;
        }
        if (value instanceof List<?> list) {
            List<Object> out = new ArrayList<>();
            for (Object item : list) out.add(normalise(item));
            return out;
        }
        if (value instanceof Double || value instanceof Float) return JsNumbers.of(((Number) value).doubleValue());
        return value;
    }

    public void setStatus(String id, String status) {
        // Deliberately no existence check: the Node backend returned {ok:true} for unknown ids.
        repo.setTransactionStatus(id, status);
    }

    public Map<String, Object> summary() {
        String today = WartinDates.formatDate(Instant.now());
        List<Map<String, Object>> rows = repo.recentTransactions(Integer.MAX_VALUE);
        long revenue = 0;
        int count = 0;
        for (Map<String, Object> row : rows) {
            if (today.equals(row.get("date"))) {
                count++;
                if ("Lunas".equals(row.get("status"))) revenue += ((Number) row.get("total")).longValue();
            }
        }
        long unpaid = rows.stream().filter(row -> "Belum Lunas".equals(row.get("status"))).count();

        List<Map<String, Object>> recent = new ArrayList<>();
        for (Map<String, Object> row : rows.subList(0, Math.min(3, rows.size()))) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", row.get("id"));
            entry.put("customer", row.get("customer"));
            entry.put("total", JsNumbers.of(row.get("total")));
            entry.put("status", row.get("status"));
            entry.put("time", row.get("time"));
            recent.add(entry);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("date", today);
        result.put("revenue", JsNumbers.of(revenue));
        result.put("count", (long) count);
        result.put("unpaid", JsNumbers.of(unpaid));
        result.put("recent", recent);
        return result;
    }
}
