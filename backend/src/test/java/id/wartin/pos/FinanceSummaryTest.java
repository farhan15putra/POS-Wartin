package id.wartin.pos;

import static org.assertj.core.api.Assertions.assertThat;

import id.wartin.pos.finance.FinanceSummary;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * financeSummary() parity with server/finance.js, using the same fixtures and expectations as
 * scripts/check-server.mjs (the WIB rollover and the empty-history case).
 */
class FinanceSummaryTest {

    private static Map<String, Object> row(String date, long total, String status) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("date", date);
        row.put("total", total);
        row.put("status", status);
        return row;
    }

    @Test
    void matchesNodeForWibRollover() {
        // 2026-12-31T17:01Z is already 01 Jan 2027 00:01 in Jakarta.
        Map<String, Object> result = FinanceSummary.compute(
            List.of(row("01 Jan 2027", 100, "Lunas"),
                row("01 Jan 2027", 80, "Belum Lunas"),
                row("01 Jan 2027", 50, "Dibatalkan")),
            List.of(row("2027-01-01", 150, "Diterima"),
                row("01 Jan 2027", 900, "Menunggu")),
            java.time.Instant.parse("2026-12-31T17:01:00Z"));

        Map<String, Object> today = cast(result.get("today"));
        assertThat(today.get("date")).isEqualTo("2027-01-01");
        assertThat(today.get("revenue")).isEqualTo(100L);
        assertThat(today.get("purchases")).isEqualTo(150L);
        assertThat(today.get("paidCount")).isEqualTo(1L);
        assertThat(today.get("unpaid")).isEqualTo(80L);
        assertThat(today.get("cancelledCount")).isEqualTo(1L);
        assertThat(today.get("balance")).isEqualTo(-50L);
    }

    @Test
    void emptyHistoryStillReportsToday() {
        Map<String, Object> result = FinanceSummary.compute(List.of(), List.of(),
            java.time.Instant.parse("2026-12-31T17:01:00Z"));
        Map<String, Object> today = cast(result.get("today"));
        assertThat(today).isNotNull();
        assertThat(today.get("revenue")).isEqualTo(0L);
        assertThat(today.get("balance")).isEqualTo(0L);
    }

    @Test
    void seededDateFormatsAreParsed() {
        // "05 Nov 2026" and "2026-11-05" must land in the same bucket.
        Map<String, Object> result = FinanceSummary.compute(
            List.of(row("05 Nov 2026", 1000, "Lunas"), row("2026-11-05", 500, "Lunas")),
            List.of(),
            java.time.Instant.parse("2026-11-05T03:00:00Z"));
        List<Map<String, Object>> history = list(result.get("history"));
        Map<String, Object> day = history.stream()
            .filter(entry -> "2026-11-05".equals(entry.get("date"))).findFirst().orElseThrow();
        assertThat(day.get("revenue")).isEqualTo(1500L);
        assertThat(day.get("paidCount")).isEqualTo(2L);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> cast(Object value) {
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> list(Object value) {
        return (List<Map<String, Object>>) value;
    }
}
