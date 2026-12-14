package id.wartin.pos.settings;

import java.util.LinkedHashMap;
import java.util.Map;

/** Default settings, copied from defaultSettings in server/seed.js. */
public final class DefaultSettings {

    private DefaultSettings() {}

    public static Map<String, String> values() {
        Map<String, String> settings = new LinkedHashMap<>();
        settings.put("store_name", "SOKIN WARTIN");
        settings.put("store_badge", "F&B POS");
        settings.put("store_tagline", "Point of Sale System");
        settings.put("store_address", "Jl. Melati No. 12, Bandung");
        settings.put("store_phone", "0812-3456-7890");
        settings.put("store_footer", "Terima kasih atas kunjungan Anda");
        return settings;
    }
}
