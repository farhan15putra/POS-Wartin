package id.wartin.pos.rules;

import java.util.Locale;

/**
 * Rupiah formatting that matches the Node backend's
 * {@code Intl.NumberFormat('id-ID', {style:'currency', currency:'IDR', maximumFractionDigits:0})}
 * followed by {@code replace(/\u00a0/g, ' ')}.
 *
 * <p>Intl produces "Rp 15.300" with a non-breaking space after "Rp"; app.js replaces that with a
 * regular space so the receipt HTML stays plain ASCII there. Rounding is half-up on the absolute
 * value (Java's Math.round), and negatives are rendered as "-Rp 1.000" like Intl does.
 */
public final class Rupiah {

    private Rupiah() {}

    public static String format(Number value) {
        double amount = value == null ? 0 : value.doubleValue();
        if (!Double.isFinite(amount)) amount = 0;
        long rounded = Math.round(amount);
        StringBuilder digits = new StringBuilder(Long.toString(Math.abs(rounded)));
        for (int i = digits.length() - 3; i > 0; i -= 3) digits.insert(i, '.');
        String sign = rounded < 0 ? "-" : "";
        return sign + "Rp " + digits;
    }

    /** Parses a JSON number the way Number(value) || 0 does for our payloads. */
    public static long toLong(Object value) {
        double amount = toDouble(value);
        return (long) amount;
    }

    public static double toDouble(Object value) {
        if (value == null) return 0;
        if (value instanceof Number number) return number.doubleValue();
        if (value instanceof Boolean bool) return bool ? 1 : 0;
        try {
            String text = String.valueOf(value).trim();
            if (text.isEmpty()) return 0;
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static String lower(Object value) {
        return value == null ? "" : String.valueOf(value).toLowerCase(Locale.ROOT);
    }

    public static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
