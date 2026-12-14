package id.wartin.pos.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.DoubleNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.LongNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Writes responses the way app.js {@code json()} did: JSON body plus the four security headers,
 * and JavaScript-shaped numbers (no trailing ".0" on integral values).
 */
@Component
public class Json {

    private final ObjectMapper mapper = new ObjectMapper();

    public ObjectMapper mapper() {
        return mapper;
    }

    /** Ordered map, so field order in responses matches what the Node backend emitted. */
    public static LinkedHashMap<String, Object> obj() {
        return new LinkedHashMap<>();
    }

    public static LinkedHashMap<String, Object> obj(Object... pairs) {
        LinkedHashMap<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) map.put(String.valueOf(pairs[i]), pairs[i + 1]);
        return map;
    }

    public void write(HttpServletResponse res, int status, Object body) throws IOException {
        write(res, status, body, Map.of());
    }

    public void write(HttpServletResponse res, int status, Object body, Map<String, String> extraHeaders) throws IOException {
        byte[] bytes = mapper.writeValueAsBytes(body);
        res.setStatus(status);
        res.setContentType("application/json; charset=utf-8");
        res.setHeader("Cache-Control", "no-store");
        res.setHeader("X-Content-Type-Options", "nosniff");
        res.setHeader("Referrer-Policy", "no-referrer");
        res.setHeader("X-Frame-Options", "DENY");
        for (Map.Entry<String, String> header : extraHeaders.entrySet()) {
            res.setHeader(header.getKey(), header.getValue());
        }
        res.setContentLength(bytes.length);
        res.getOutputStream().write(bytes);
    }

    public void error(HttpServletResponse res, int status, String message) throws IOException {
        write(res, status, obj("error", message));
    }

    /**
     * Parses a request body like {@code JSON.parse(text || '{}')} and normalises numbers so an
     * integral double coming off the wire (15300.0) prints back as 15300, as JavaScript would.
     */
    public JsonNode parseBody(byte[] raw) {
        if (raw == null || raw.length == 0) return mapper.createObjectNode();
        JsonNode node;
        try {
            node = mapper.readTree(raw);
        } catch (IOException e) {
            throw new ApiException(500, "JSON tidak valid");
        }
        return normalize(node);
    }

    private JsonNode normalize(JsonNode node) {
        if (node == null) return null;
        JsonNodeFactory factory = mapper.getNodeFactory();
        if (node.isObject()) {
            ObjectNode object = factory.objectNode();
            node.fields().forEachRemaining(entry -> object.set(entry.getKey(), normalize(entry.getValue())));
            return object;
        }
        if (node.isArray()) {
            var array = factory.arrayNode();
            node.forEach(item -> array.add(normalize(item)));
            return array;
        }
        if (node.isDouble() || node.isFloat()) {
            double value = node.doubleValue();
            if (value == Math.rint(value) && Math.abs(value) < 1e15) return LongNode.valueOf((long) value);
            return DoubleNode.valueOf(value);
        }
        return node;
    }
}
