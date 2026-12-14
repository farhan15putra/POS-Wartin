package id.wartin.pos.transactions;

import id.wartin.pos.rules.JsNumbers;
import id.wartin.pos.rules.Rupiah;
import java.util.List;
import java.util.Map;

/**
 * The printable receipt at GET /receipt/{id}, ported from receiptHtml() in app.js.
 *
 * <p>Every interpolated value goes through {@link #esc}, which is the same escape chain the Node
 * code applied (and the same order, so already-escaped entities are not double-escaped). Fields
 * the Node version did not escape are still escaped here, which can only make the output safer;
 * it never changes the bytes for values that contain no HTML metacharacters.
 */
public final class ReceiptHtml {

    private ReceiptHtml() {}

    static String esc(Object value) {
        String text = value == null ? "" : String.valueOf(value);
        return text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;");
    }

    private static String money(Object value) {
        return Rupiah.format(JsNumbers.toDouble(value));
    }

    @SuppressWarnings("unchecked")
    public static String render(Map<String, Object> receipt, Map<String, String> settings) {
        StringBuilder rows = new StringBuilder();
        Object itemsValue = receipt.get("items");
        if (itemsValue instanceof List<?> items) {
            for (Object itemValue : items) {
                if (!(itemValue instanceof Map<?, ?> item)) continue;
                Map<String, Object> line = (Map<String, Object>) item;
                rows.append("\n    <div class=\"row\"><span>").append(esc(line.get("qty")))
                    .append("x ").append(esc(line.get("name")))
                    .append("</span><span>").append(esc(money(line.get("total"))))
                    .append("</span></div>");
                Object summary = line.get("summary");
                if (summary != null && !String.valueOf(summary).isEmpty()) {
                    rows.append("\n    <div class=\"note\">(").append(esc(summary)).append(")</div>");
                }
                Object note = line.get("note");
                if (note != null && !String.valueOf(note).isEmpty()) {
                    rows.append("\n    <div class=\"note\">* ").append(esc(note)).append("</div>");
                }
            }
        }

        Object cash = receipt.get("cash");
        boolean hasCash = cash != null && JsNumbers.toDouble(cash) != 0;

        StringBuilder html = new StringBuilder();
        html.append("<!doctype html>\n")
            .append("<html lang=\"id\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">\n")
            .append("<title>Struk ").append(esc(receipt.get("code"))).append(" — POS Wartin</title>\n")
            .append("<style>\n")
            .append("  body{margin:0;background:#f3f4ec;color:#17332c;font-family:'Plus Jakarta Sans',system-ui,sans-serif;padding:24px}\n")
            .append("  .toolbar{max-width:300px;margin:0 auto 16px;display:flex;gap:8px}\n")
            .append("  button{flex:1;min-height:44px;border:0;border-radius:10px;background:#1e6b4f;color:#fff;font:600 14px inherit;cursor:pointer}\n")
            .append("  .receipt{max-width:300px;margin:0 auto;background:#fff;padding:20px;font:12px/1.6 ui-monospace,monospace;color:#111;box-shadow:0 2px 8px rgb(0 0 0 / 12%)}\n")
            .append("  .center{text-align:center}.bold{font-weight:700}.line{border-top:1px dashed #111;margin:10px 0}\n")
            .append("  .row{display:flex;justify-content:space-between;gap:8px}.note{font-size:10px;padding-left:12px;font-style:italic}\n")
            .append("  @media print{body{background:#fff;padding:0}.toolbar{display:none}.receipt{box-shadow:none;max-width:none}}\n")
            .append("</style></head><body>\n")
            .append("<div class=\"toolbar\"><button onclick=\"window.print()\">Cetak struk</button><button onclick=\"window.close()\">Tutup</button></div>\n")
            .append("<section class=\"receipt\">\n")
            .append("  <p class=\"center bold\">*** ").append(esc(settings.get("store_name"))).append(' ')
            .append(esc(settings.get("store_badge"))).append(" ***</p>\n")
            .append("  <p class=\"center\">").append(esc(settings.get("store_address"))).append("</p>\n")
            .append("  <p class=\"center\">Telp: ").append(esc(settings.get("store_phone"))).append("</p>\n")
            .append("  <div class=\"line\"></div>\n")
            .append("  <div class=\"row\"><span>No: ").append(esc(receipt.get("code"))).append("</span><span>")
            .append(esc(receipt.get("time"))).append("</span></div>\n")
            .append("  <div class=\"row\"><span>Kasir: ").append(esc(receipt.get("cashier"))).append("</span><span>")
            .append(esc(receipt.get("date"))).append("</span></div>\n")
            .append("  <div class=\"row\"><span>Pesanan</span><span>").append(esc(receipt.get("orderLabel"))).append("</span></div>\n")
            .append("  <div class=\"line\"></div>\n")
            .append(rows)
            .append("\n  <div class=\"line\"></div>\n")
            .append("  <div class=\"row\"><span>Subtotal</span><span>").append(esc(money(receipt.get("subtotal")))).append("</span></div>\n")
            .append("  <div class=\"row\"><span>Diskon</span><span>").append(esc(money(receipt.get("discount")))).append("</span></div>\n")
            .append("  <div class=\"line\"></div>\n")
            .append("  <div class=\"row bold\"><span>TOTAL</span><span>").append(esc(money(receipt.get("total")))).append("</span></div>\n")
            .append("  <div class=\"line\"></div>\n")
            .append("  <div class=\"row\"><span>Bayar (").append(esc(receipt.get("methodLabel"))).append(")</span><span>")
            .append(esc(money(hasCash ? cash : receipt.get("total")))).append("</span></div>\n");
        if (hasCash) {
            html.append("  <div class=\"row\"><span>Kembali</span><span>")
                .append(esc(money(receipt.get("change")))).append("</span></div>\n");
        }
        html.append("  <div class=\"line\"></div>\n")
            .append("  <p class=\"center\">").append(esc(settings.get("store_footer"))).append("</p>\n")
            .append("  <p class=\"center\">-- WARTIN POS v1.0 --</p>\n")
            .append("</section>\n")
            .append("</body></html>");
        return html.toString();
    }
}
