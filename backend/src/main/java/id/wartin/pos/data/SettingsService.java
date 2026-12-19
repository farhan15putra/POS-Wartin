package id.wartin.pos.data;

import id.wartin.pos.rules.JsNumbers;
import id.wartin.pos.rules.WartinDates;
import id.wartin.pos.settings.DefaultSettings;
import id.wartin.pos.web.ApiException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SettingsService {
    private final CollectionsRepository repo;

    public SettingsService(CollectionsRepository repo) {
        this.repo = repo;
    }

    public Map<String, String> readSettings() {
        Map<String, String> settings = DefaultSettings.values();
        for (Map<String, Object> row : repo.readSettings()) {
            settings.put((String) row.get("key"), (String) row.get("value"));
        }
        return settings;
    }

    public Map<String, String> payloadSettings(Map<String, Object> payload) {
        Object nested = payload.get("settings");
        if (nested != null && !(nested instanceof Map<?, ?>)) {
            throw new ApiException(400, "Format pengaturan tidak valid.");
        }
        Map<?, ?> values = nested instanceof Map<?, ?> map ? map : payload;
        Map<String, String> settings = new LinkedHashMap<>();
        for (String key : DefaultSettings.values().keySet()) {
            if (!values.containsKey(key)) continue;
            Object value = values.get(key);
            if (value != null && !(value instanceof String || value instanceof Number || value instanceof Boolean)) {
                throw new ApiException(400, "Nilai pengaturan tidak valid.");
            }
            settings.put(key, value == null ? "" : value.toString());
        }
        return settings;
    }

    @Transactional
    public void writeSettings(Map<String, String> settings) {
        repo.writeSettings(settings);
    }

    public Map<String, Object> bootstrap() {
        Map<String, Object> meta = repo.readOpnameMeta();
        if (meta == null) meta = Map.of();
        Number order = JsNumbers.orZero(repo.readMeta("order_number"));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("settings", readSettings());
        data.put("products", repo.readProducts());
        data.put("categories", repo.readCategories());
        data.put("discounts", repo.readDiscounts());
        data.put("ingredients", repo.readIngredients());
        data.put("incoming", repo.readIncoming());
        data.put("opname", Map.of("code", meta.getOrDefault("code", ""), "officer", meta.getOrDefault("officer", ""),
            "started", meta.getOrDefault("started", ""), "rows", repo.readOpnameRows()));
        data.put("transactions", repo.recentTransactions(Integer.MAX_VALUE));
        data.put("orderNumber", order.longValue() == 0 ? 42 : order);
        data.put("fetchedAt", WartinDates.isoInstant(Instant.now()));
        return data;
    }
}
