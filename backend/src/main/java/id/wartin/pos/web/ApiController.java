package id.wartin.pos.web;

import com.fasterxml.jackson.databind.JsonNode;
import id.wartin.pos.auth.AuthService;
import id.wartin.pos.auth.SessionStore;
import id.wartin.pos.data.CollectionsRepository;
import id.wartin.pos.data.SettingsService;
import id.wartin.pos.finance.FinanceSummary;
import id.wartin.pos.transactions.ReceiptHtml;
import id.wartin.pos.transactions.TransactionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * The HTTP surface of app.js, route for route. Mapping annotations only select the handler;
 * the responses (status codes, headers, Indonesian error text) are written by {@link Json} so
 * they stay byte-compatible with the Node backend instead of Spring's defaults.
 */
@RestController
public class ApiController {

    private final Json json;
    private final AuthService auth;
    private final SessionStore sessions;
    private final SettingsService settings;
    private final CollectionsRepository repo;
    private final TransactionService transactions;

    public ApiController(Json json, AuthService auth, SessionStore sessions, SettingsService settings,
                         CollectionsRepository repo, TransactionService transactions) {
        this.json = json;
        this.auth = auth;
        this.sessions = sessions;
        this.settings = settings;
        this.repo = repo;
        this.transactions = transactions;
    }

    private static String ip(HttpServletRequest request) {
        String remote = request.getRemoteAddr();
        return remote == null ? "unknown" : remote;
    }

    // ------------------------------------------------------------------ auth

    @GetMapping("/api/health")
    public void health(HttpServletResponse res) throws IOException {
        json.write(res, 200, Json.obj("ok", true));
    }

    @PostMapping("/api/login")
    public void login(HttpServletRequest req, HttpServletResponse res, @RequestBody(required = false) byte[] raw) throws IOException {
        JsonNode body = json.parseBody(raw);
        Map<String, Object> result = auth.loginResult(ip(req), body);
        String token = (String) result.remove("token");
        json.write(res, 200, Json.obj("user", result.get("user")),
            Map.of("Set-Cookie", sessions.sessionCookie(token)));
    }

    @PostMapping("/api/logout")
    public void logout(HttpServletRequest req, HttpServletResponse res) throws IOException {
        auth.logout(req.getHeader("Cookie"));
        json.write(res, 200, Json.obj("ok", true), Map.of("Set-Cookie", sessions.clearedCookie()));
    }

    @GetMapping("/api/me")
    public void me(HttpServletRequest req, HttpServletResponse res) throws IOException {
        Map<String, Object> user = auth.currentUser(req.getHeader("Cookie"));
        json.write(res, 200, Json.obj("user", auth.publicUser(user)));
    }

    @PostMapping("/api/change-password")
    public void changePassword(HttpServletRequest req, HttpServletResponse res, @RequestBody(required = false) byte[] raw) throws IOException {
        JsonNode body = json.parseBody(raw);
        auth.changePassword(req.getHeader("Cookie"), body);
        json.write(res, 200, Json.obj("ok", true), Map.of("Set-Cookie", sessions.clearedCookie()));
    }

    // ------------------------------------------------------------------ bootstrap & collections

    @GetMapping("/api/bootstrap")
    public void bootstrap(HttpServletRequest req, HttpServletResponse res) throws IOException {
        auth.requireUser(req.getHeader("Cookie"));
        json.write(res, 200, settings.bootstrap());
    }

    @PutMapping("/api/collection/{name}")
    public void saveCollection(HttpServletRequest req, HttpServletResponse res, @PathVariable String name,
                               @RequestBody(required = false) byte[] raw) throws IOException {
        JsonNode body = json.parseBody(raw);
        switch (name) {
            case "products" -> {
                auth.requireRole(req.getHeader("Cookie"), "admin");
                List<JsonNode> items = items(body);
                repoInTransaction(() -> repo.writeProducts(items));
                json.write(res, 200, Json.obj("ok", true, "count", (long) items.size()));
            }
            case "categories" -> {
                auth.requireRole(req.getHeader("Cookie"), "admin");
                List<JsonNode> items = items(body);
                repoInTransaction(() -> repo.writeCategories(items));
                json.write(res, 200, Json.obj("ok", true, "count", (long) items.size()));
            }
            case "discounts" -> {
                auth.requireRole(req.getHeader("Cookie"), "admin");
                List<JsonNode> items = items(body);
                repoInTransaction(() -> repo.writeDiscounts(items));
                json.write(res, 200, Json.obj("ok", true, "count", (long) items.size()));
            }
            case "ingredients" -> {
                auth.requireRole(req.getHeader("Cookie"), "admin", "staf-gudang");
                List<JsonNode> items = items(body);
                repoInTransaction(() -> repo.writeIngredients(items));
                json.write(res, 200, Json.obj("ok", true, "count", (long) items.size()));
            }
            case "incoming" -> {
                auth.requireRole(req.getHeader("Cookie"), "admin", "staf-gudang");
                List<JsonNode> items = items(body);
                repoInTransaction(() -> repo.writeIncoming(items));
                json.write(res, 200, Json.obj("ok", true, "count", (long) items.size()));
            }
            default -> json.error(res, 404, "Endpoint tidak ditemukan.");
        }
    }

    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.transaction.support.TransactionTemplate transactionTemplate;

    private void repoInTransaction(Runnable work) {
        transactionTemplate.executeWithoutResult(status -> work.run());
    }

    private static List<JsonNode> items(JsonNode body) {
        JsonNode items = body.get("items");
        if (items == null || !items.isArray()) throw new ApiException(400, "Format items tidak valid.");
        List<JsonNode> list = new ArrayList<>();
        items.forEach(list::add);
        return list;
    }

    @PostMapping("/api/products/{id}/availability")
    public void availability(HttpServletRequest req, HttpServletResponse res, @PathVariable long id,
                             @RequestBody(required = false) byte[] raw) throws IOException {
        auth.requireRole(req.getHeader("Cookie"), "admin", "kasir");
        JsonNode body = json.parseBody(raw);
        repo.setProductAvailability(id, body.path("available").asBoolean(false));
        json.write(res, 200, Json.obj("ok", true));
    }

    @PutMapping("/api/opname")
    public void saveOpname(HttpServletRequest req, HttpServletResponse res, @RequestBody(required = false) byte[] raw) throws IOException {
        auth.requireRole(req.getHeader("Cookie"), "admin", "staf-gudang");
        JsonNode body = json.parseBody(raw);
        JsonNode rows = body.get("rows");
        if (rows == null || !rows.isArray()) throw new ApiException(400, "Format rows tidak valid.");
        List<JsonNode> list = new ArrayList<>();
        rows.forEach(list::add);
        repoInTransaction(() -> repo.writeOpnameRows(list));
        json.write(res, 200, Json.obj("ok", true));
    }

    // ------------------------------------------------------------------ transactions

    @PostMapping("/api/transactions")
    public void createTransaction(HttpServletRequest req, HttpServletResponse res, @RequestBody(required = false) byte[] raw) throws IOException {
        Map<String, Object> user = auth.requireRole(req.getHeader("Cookie"), "admin", "kasir");
        Map<String, Object> created = transactions.create(json.parseBody(raw), user, java.time.Instant.now());
        json.write(res, 201, created);
    }

    @PostMapping("/api/transactions/{id}/status")
    public void setStatus(HttpServletRequest req, HttpServletResponse res, @PathVariable String id,
                          @RequestBody(required = false) byte[] raw) throws IOException {
        auth.requireRole(req.getHeader("Cookie"), "admin", "kasir");
        JsonNode body = json.parseBody(raw);
        String status = CollectionsRepository.text(body, "status");
        if (!(status.equals("Lunas") || status.equals("Belum Lunas") || status.equals("Dibatalkan"))) {
            throw new ApiException(400, "Status tidak dikenal.");
        }
        transactions.setStatus(id, status);
        json.write(res, 200, Json.obj("ok", true));
    }

    @GetMapping("/api/transactions/{id}/receipt")
    public void receipt(HttpServletRequest req, HttpServletResponse res, @PathVariable String id) throws IOException {
        auth.requireRole(req.getHeader("Cookie"), "admin", "kasir");
        Map<String, Object> receipt = transactions.receiptOf(id);
        if (receipt == null) throw new ApiException(404, "Transaksi tidak ditemukan.");
        json.write(res, 200, Json.obj("receipt", receipt));
    }

    @GetMapping("/api/summary")
    public void summary(HttpServletRequest req, HttpServletResponse res) throws IOException {
        auth.requireRole(req.getHeader("Cookie"), "admin", "kasir");
        json.write(res, 200, transactions.summary());
    }

    @GetMapping("/api/finance")
    public void finance(HttpServletRequest req, HttpServletResponse res) throws IOException {
        auth.requireRole(req.getHeader("Cookie"), "owner");
        json.write(res, 200, FinanceSummary.compute(
            repo.readFinanceRows(), repo.readIncomingFinanceRows(), java.time.Instant.now()));
    }

    // ------------------------------------------------------------------ settings

    @GetMapping("/api/settings")
    public void getSettings(HttpServletRequest req, HttpServletResponse res) throws IOException {
        auth.requireRole(req.getHeader("Cookie"), "admin");
        json.write(res, 200, Json.obj("settings", settings.readSettings()));
    }

    @PutMapping("/api/settings")
    public void putSettings(HttpServletRequest req, HttpServletResponse res, @RequestBody(required = false) byte[] raw) throws IOException {
        auth.requireRole(req.getHeader("Cookie"), "admin");
        JsonNode body = json.parseBody(raw);
        Map<String, Object> payload = json.mapper().convertValue(body, new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
        settings.writeSettings(settings.payloadSettings(payload));
        json.write(res, 200, Json.obj("ok", true, "settings", settings.readSettings()));
    }

    // ------------------------------------------------------------------ users

    @GetMapping("/api/users")
    public void listUsers(HttpServletRequest req, HttpServletResponse res) throws IOException {
        auth.requireRole(req.getHeader("Cookie"), "admin");
        json.write(res, 200, Json.obj("users", auth.listUsers()));
    }

    @PostMapping("/api/users")
    public void createUser(HttpServletRequest req, HttpServletResponse res, @RequestBody(required = false) byte[] raw) throws IOException {
        Map<String, Object> actor = auth.requireRole(req.getHeader("Cookie"), "admin");
        json.write(res, 201, auth.createUser(actor, json.parseBody(raw)));
    }

    @PostMapping("/api/users/{id}")
    public void updateUser(HttpServletRequest req, HttpServletResponse res, @PathVariable long id,
                           @RequestBody(required = false) byte[] raw) throws IOException {
        Map<String, Object> actor = auth.requireRole(req.getHeader("Cookie"), "admin");
        json.write(res, 200, auth.updateUser(actor, id, json.parseBody(raw)));
    }

    @PostMapping("/api/users/{id}/toggle")
    public void toggleUser(HttpServletRequest req, HttpServletResponse res, @PathVariable long id) throws IOException {
        Map<String, Object> actor = auth.requireRole(req.getHeader("Cookie"), "admin");
        json.write(res, 200, auth.toggleUser(actor, id));
    }

    // ------------------------------------------------------------------ printable receipt

    @GetMapping("/receipt/{id}")
    public void print(HttpServletRequest req, HttpServletResponse res, @PathVariable String id) throws IOException {
        auth.requireRole(req.getHeader("Cookie"), "admin", "kasir");
        Map<String, Object> receipt = transactions.receiptOf(id);
        if (receipt == null) {
            byte[] bytes = "Struk tidak ditemukan.".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            res.setStatus(404);
            res.setContentType("text/plain; charset=utf-8");
            res.setContentLength(bytes.length);
            res.getOutputStream().write(bytes);
            return;
        }
        byte[] bytes = ReceiptHtml.render(receipt, settings.readSettings())
            .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        res.setStatus(200);
        res.setContentType("text/html; charset=utf-8");
        res.setHeader("Cache-Control", "no-store");
        res.setContentLength(bytes.length);
        res.getOutputStream().write(bytes);
    }

    // ------------------------------------------------------------------ fallbacks

    @GetMapping("/api/**")
    public void notFoundApi(HttpServletResponse res) throws IOException {
        json.error(res, 404, "Endpoint tidak ditemukan.");
    }
}
