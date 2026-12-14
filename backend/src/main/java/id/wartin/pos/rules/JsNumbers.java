package id.wartin.pos.rules;

import java.math.BigDecimal;

/**
 * JSON numbers must look like JavaScript's.
 *
 * <p>JavaScript has a single number type and {@code JSON.stringify} writes an integral value
 * without a decimal point: the SQLite REAL column holding 4 becomes {@code 4}, not {@code 4.0}.
 * JDBC hands those columns to us as {@link Double}, so every numeric field that goes out as JSON
 * is passed through here first. Without this the API would still "work", but the payload would no
 * longer be a drop-in replacement.
 */
public final class JsNumbers {

    private JsNumbers() {}

    /** Returns a Long when the value is integral (as JS prints it), otherwise a Double. */
    public static Number of(double value) {
        if (!Double.isFinite(value)) return null; // JSON.stringify(NaN) / (Infinity) => null
        if (value == Math.rint(value) && Math.abs(value) < 1e15) return (long) value;
        return value;
    }

    public static Number of(Number value) {
        if (value == null) return null;
        if (value instanceof Double || value instanceof Float) return of(value.doubleValue());
        return value;
    }

    public static Number of(Object value) {
        if (value == null) return null;
        if (value instanceof Number number) return of(number);
        if (value instanceof Boolean bool) return bool ? 1L : 0L;
        try {
            return of(Double.parseDouble(String.valueOf(value).trim()));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Number(value) || 0 semantics, then JS-shaped output. */
    public static Number orZero(Object value) {
        Number number = of(value);
        return number == null ? 0L : number;
    }

    /** Reads a column as a double without losing the JS view of it. */
    public static double toDouble(Object value) {
        if (value == null) return 0;
        if (value instanceof Number number) return number.doubleValue();
        if (value instanceof Boolean bool) return bool ? 1 : 0;
        try {
            return Double.parseDouble(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Strips a trailing ".0" from BigDecimal-style output, used by the seed loader. */
    public static Number of(BigDecimal value) {
        return value == null ? null : of(value.doubleValue());
    }
}
