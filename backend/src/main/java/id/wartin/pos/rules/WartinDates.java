package id.wartin.pos.rules;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Locale-independent replacements for the Intl calls the Node backend makes.
 *
 * <p>Java's default month names must never be used: receipt dates, {@code dateKey()} and
 * {@code financeSummary()} all read the same "dd MMM yyyy" Indonesian shape, so the month array is
 * spelled out here just like in src/lib/pos-rules.js.
 */
public final class WartinDates {

    public static final ZoneId JAKARTA = ZoneId.of("Asia/Jakarta");

    private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des"};
    private static final String[] MONTHS_LOWER = {"jan", "feb", "mar", "apr", "mei", "jun", "jul", "agu", "sep", "okt", "nov", "des"};

    private static final DateTimeFormatter ISO_SECONDS =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.ROOT).withZone(ZoneId.of("UTC"));

    /**
     * Separator between hour and minute.
     *
     * <p>Deliberate choice, worth knowing about: the Java format uses ':' ("14:22"), which is what
     * the brief specifies and what the seeded rows in server/seed.js contain. The Node backend,
     * however, built its clock with Intl.DateTimeFormat('id-ID', ...) and the CLDR data shipped in
     * current Node renders Indonesian times with a dot ("14.22"). Rows written by the old backend
     * therefore contain dots, while seeded rows contain colons. Change this one constant to '.'
     * to reproduce the old runtime byte for byte.
     */
    private static final String TIME_SEPARATOR = ":";

    private WartinDates() {}

    /** "05 Nov 2026" in Asia/Jakarta, matching Intl.DateTimeFormat('id-ID', {day,month:'short',year}). */
    public static String formatDate(Instant instant) {
        ZonedDateTime at = instant.atZone(JAKARTA);
        return String.format(Locale.ROOT, "%02d %s %d",
            at.getDayOfMonth(), MONTHS[at.getMonthValue() - 1], at.getYear());
    }

    /** "HH:mm" in Asia/Jakarta, matching the hour/minute part of Intl.DateTimeFormat('id-ID'). */
    public static String formatTime(Instant instant) {
        ZonedDateTime at = instant.atZone(JAKARTA);
        return String.format(Locale.ROOT, "%02d%s%02d", at.getHour(), TIME_SEPARATOR, at.getMinute());
    }

    /** The clock label stored on receipts and shown in the UI: "HH:mm WIB". */
    public static String formatTimeWib(Instant instant) {
        return formatTime(instant) + " WIB";
    }

    /** Equivalent of dateKey() for a Date object: the Jakarta calendar day as "yyyy-MM-dd". */
    public static String dateKey(Instant instant) {
        return instant.atZone(JAKARTA).toLocalDate().toString();
    }

    /** Today's key in Jakarta, used by financeSummary's "today" bucket. */
    public static String todayKey(Instant now) {
        return now.atZone(JAKARTA).toLocalDate().toString();
    }

    /** The Java equivalent of new Date().toISOString(): UTC with milliseconds and a Z. */
    public static String isoInstant(Instant instant) {
        return ISO_SECONDS.format(instant);
    }

    /**
     * Equivalent of dateKey(String) in src/lib/pos-rules.js.
     *
     * <p>Accepts "YYYY-MM-DD" unchanged, or "d MMM yyyy" (e.g. "05 Nov 2026") converted to the ISO
     * shape. Anything else yields "" -- callers in financeSummary rely on that to skip rows.
     */
    public static String dateKey(String value) {
        if (value == null) return "";
        if (value.matches("\\d{4}-\\d{2}-\\d{2}")) return value;
        String trimmed = value.trim();
        String[] parts = trimmed.split("\\s+");
        if (parts.length != 3) return "";
        String day = parts[0];
        String month = parts[1];
        String year = parts[2];
        if (!day.matches("\\d{1,2}") || !year.matches("\\d{4}")) return "";
        int index = -1;
        String lower = month.toLowerCase(Locale.ROOT);
        for (int i = 0; i < MONTHS_LOWER.length; i++) {
            if (MONTHS_LOWER[i].equals(lower)) {
                index = i;
                break;
            }
        }
        if (index < 0) return "";
        return String.format(Locale.ROOT, "%s-%02d-%02d", year, index + 1, Integer.parseInt(day));
    }

    /** Convenience for tests and seeding: parses "dd MMM yyyy" into a LocalDate. */
    public static LocalDate parseReceiptDate(String value) {
        String key = dateKey(value);
        return key.isEmpty() ? null : LocalDate.parse(key);
    }
}
