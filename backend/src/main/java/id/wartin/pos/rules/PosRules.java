package id.wartin.pos.rules;

import static id.wartin.pos.rules.Rupiah.toDouble;

import id.wartin.pos.rules.PosModels.Ingredient;
import id.wartin.pos.rules.PosModels.Line;
import id.wartin.pos.rules.PosModels.Product;
import id.wartin.pos.rules.PosModels.Promo;
import id.wartin.pos.rules.PosModels.Totals;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Java port of src/lib/pos-rules.js -- the single source of truth for prices, discounts, stock
 * gating and receipt summaries.
 *
 * <p>Arithmetic is done in {@code double} on purpose, because the JavaScript original runs on
 * IEEE-754 doubles: {@code Math.round} is emulated with {@link Math#round(double)} (which is
 * floor(x + 0.5) for positive values and rounds half up for negatives, the same as the spec's
 * required behaviour) and no BigDecimal is introduced, so a value that would drift in JS drifts
 * identically here. The parity vectors in pos-vectors.json were produced by the original module.
 */
public final class PosRules {

    private PosRules() {}

    /** Math.round() of pos-rules.js, which is half-up towards +Infinity, not Java's half-even. */
    static double jsRound(double value) {
        return Math.floor(value + 0.5);
    }

    public static boolean isPromoActive(Promo promo) {
        return promo != null && Boolean.TRUE.equals(promo.active());
    }

    /** basePrice(): the promo percent of the menu itself, clamped to 0..100. */
    public static double basePrice(Line line) {
        double price = toDouble(line.price());
        double percent = line.promoPercent();
        if (!Double.isFinite(percent)) percent = 0;
        double clamped = Math.min(100, Math.max(0, percent));
        return jsRound(price * (1 - clamped / 100));
    }

    public static double lineUnit(Line line) {
        return basePrice(line) + toDouble(line.extra());
    }

    public static double lineTotal(Line line) {
        return lineUnit(line) * line.qty();
    }

    /**
     * orderTotals(): per line the biggest discount wins (menu promo vs order promo, not stacked)
     * and add-ons never receive a percent discount.
     */
    public static Totals orderTotals(List<Line> lines, Promo promo) {
        double subtotal = 0;
        double menuTotal = 0;
        for (Line line : lines) {
            subtotal += (toDouble(line.price()) + toDouble(line.extra())) * line.qty();
            menuTotal += lineTotal(line);
        }
        double menuDiscount = subtotal - menuTotal;

        if (!isPromoActive(promo) || menuTotal < toDouble(promo.min())) {
            return new Totals(subtotal, menuTotal, menuDiscount, 0, menuTotal, menuDiscount);
        }

        String scope = String.valueOf(promo.scope() == null ? "" : promo.scope()).toLowerCase(Locale.ROOT);
        List<Line> eligible = new ArrayList<>();
        for (Line line : lines) {
            String name = line.name() == null ? "" : line.name().toLowerCase(Locale.ROOT);
            String category = line.category() == null ? "" : line.category().toLowerCase(Locale.ROOT);
            if (scope.equals("semua menu") || name.equals(scope) || category.equals(scope)) eligible.add(line);
        }

        double promoDiscount;
        if ("amount".equals(promo.type())) {
            double gross = 0;
            double net = 0;
            for (Line line : eligible) {
                gross += (toDouble(line.price()) + toDouble(line.extra())) * line.qty();
                net += lineTotal(line);
            }
            promoDiscount = Math.max(0, Math.min(toDouble(promo.value()), gross) - (gross - net));
        } else {
            double rate = Math.min(100, Math.max(0, toDouble(promo.value())));
            promoDiscount = 0;
            for (Line line : eligible) {
                double price = toDouble(line.price());
                double perUnit = Math.max(0, jsRound(price * rate / 100) - (price - basePrice(line)));
                promoDiscount += perUnit * line.qty();
            }
        }

        double total = Math.max(0, menuTotal - promoDiscount);
        return new Totals(subtotal, menuTotal, menuDiscount, promoDiscount, total, subtotal - total);
    }

    /** productAvailable(), including the BHK-019 rule for the two tea SKUs. */
    public static boolean productAvailable(Product product, List<Ingredient> ingredients) {
        if (product == null) return false;
        if (Boolean.FALSE.equals(product.available())) return false;
        double stock = product.stock() == null ? 1 : product.stock();
        if (stock <= 0) return false;

        List<String> codes = product.ingredientCodes();
        if (codes == null) {
            String sku = product.sku();
            codes = ("MNM-001".equals(sku) || "MNM-002".equals(sku)) ? List.of("BHK-019") : List.of();
        }
        for (String code : codes) {
            boolean found = false;
            for (Ingredient ingredient : ingredients) {
                if (code.equals(ingredient.code()) && toDouble(ingredient.stock()) > 0) {
                    found = true;
                    break;
                }
            }
            if (!found) return false;
        }
        return true;
    }

    /** nextTransactionNumber(): highest TRX-<n> prefix + 1. */
    public static int nextTransactionNumber(List<String> ids) {
        int max = 0;
        for (String id : ids) {
            if (id == null) continue;
            // /^TRX-(\d+)(?:-|$)/
            if (!id.startsWith("TRX-")) continue;
            int i = 4;
            int start = i;
            while (i < id.length() && Character.isDigit(id.charAt(i))) i++;
            if (i == start) continue;
            if (i < id.length() && id.charAt(i) != '-') continue;
            try {
                max = Math.max(max, Integer.parseInt(id.substring(start, i)));
            } catch (NumberFormatException ignored) {
                // Node's Number() would yield Infinity/NaN here; keeping the running max matches it.
            }
        }
        return max + 1;
    }

    /** receiptSummary(): the fallback receipt used when the stored JSON is missing or unreadable. */
    public static ReceiptSummary receiptSummary(String id, String date, String time, String customer,
                                                 String cashier, double total, String method, String status) {
        return new ReceiptSummary("#" + id, date, time, customer, cashier, List.of(), total, 0, total,
            method, method, 0, 0, true, status);
    }

    @com.fasterxml.jackson.annotation.JsonPropertyOrder({
        "code", "date", "time", "orderLabel", "cashier", "items", "subtotal", "discount",
        "total", "method", "methodLabel", "cash", "change", "summaryOnly", "status"
    })
    public record ReceiptSummary(
        String code,
        String date,
        String time,
        String orderLabel,
        String cashier,
        List<Object> items,
        double subtotal,
        double discount,
        double total,
        String method,
        String methodLabel,
        double cash,
        double change,
        boolean summaryOnly,
        String status
    ) {}
}
