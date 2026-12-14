package id.wartin.pos.finance;

import id.wartin.pos.rules.JsNumbers;
import id.wartin.pos.rules.WartinDates;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Port of server/finance.js financeSummary().
 *
 * <p>Known behaviour kept on purpose (point 3 of the migration brief): "today" is computed from
 * {@code new Date()} through {@link WartinDates#todayKey}, which reads the Jakarta calendar day.
 * finance.js instead used the <em>server's</em> local zone via {@code dateKey(new Date())}. On a
 * server running in Asia/Jakarta the two agree; on a UTC host they differ for the last seven
 * hours of the Jakarta day. This is scheduled to be confirmed before changing.
 */
public final class FinanceSummary {

    private FinanceSummary() {}

    private static Map<String, Object> day(String date) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("date", date);
        entry.put("revenue", 0L);
        entry.put("purchases", 0L);
        entry.put("paidCount", 0L);
        entry.put("unpaid", 0L);
        entry.put("cancelledCount", 0L);
        return entry;
    }

    @SuppressWarnings("unchecked")
    private static void add(Map<String, Object> entry, String field, long amount) {
        entry.put(field, ((Number) entry.get(field)).longValue() + amount);
    }

    public static Map<String, Object> compute(List<Map<String, Object>> transactions,
                                              List<Map<String, Object>> incoming,
                                              String today) {
        Map<String, Map<String, Object>> days = new LinkedHashMap<>();
        days.computeIfAbsent(today, FinanceSummary::day);

        for (Map<String, Object> row : transactions) {
            String date = WartinDates.dateKey((String) row.get("date"));
            if (date.isEmpty()) continue;
            Map<String, Object> entry = days.computeIfAbsent(date, FinanceSummary::day);
            String status = (String) row.get("status");
            long total = ((Number) JsNumbers.of(row.get("total"))).longValue();
            if ("Lunas".equals(status)) {
                add(entry, "revenue", total);
                add(entry, "paidCount", 1);
            } else if ("Belum Lunas".equals(status)) {
                add(entry, "unpaid", total);
            } else if ("Dibatalkan".equals(status)) {
                add(entry, "cancelledCount", 1);
            }
        }

        for (Map<String, Object> row : incoming) {
            String date = WartinDates.dateKey((String) row.get("date"));
            if (!date.isEmpty() && "Diterima".equals(row.get("status"))) {
                add(days.computeIfAbsent(date, FinanceSummary::day), "purchases",
                    ((Number) JsNumbers.of(row.get("total"))).longValue());
            }
        }

        List<Map<String, Object>> history = new ArrayList<>(days.values());
        // Newest first; the JS compared strings with localeCompare on yyyy-MM-dd keys.
        history.sort((a, b) -> ((String) b.get("date")).compareTo((String) a.get("date")));

        List<Map<String, Object>> withBalance = new ArrayList<>();
        Map<String, Object> todayEntry = null;
        for (Map<String, Object> entry : history) {
            Map<String, Object> copy = new LinkedHashMap<>(entry);
            long revenue = ((Number) copy.get("revenue")).longValue();
            long purchases = ((Number) copy.get("purchases")).longValue();
            copy.put("balance", revenue - purchases);
            if (today.equals(copy.get("date"))) todayEntry = copy;
            withBalance.add(copy);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("today", todayEntry);
        result.put("history", withBalance);
        return result;
    }

    public static Map<String, Object> compute(List<Map<String, Object>> transactions,
                                              List<Map<String, Object>> incoming,
                                              Instant now) {
        return compute(transactions, incoming, WartinDates.todayKey(now));
    }
}
