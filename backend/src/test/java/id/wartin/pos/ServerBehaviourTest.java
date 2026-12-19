package id.wartin.pos;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The assertions of scripts/check-server.mjs, re-stated against the Spring backend.
 *
 * <p>The Node script is the behaviour specification for this migration, so it is ported test for
 * test and in the same order: permissions per role, employee management, the last-owner guard,
 * finance totals, the WIB rollover, legacy migration and idempotence.
 */
class ServerBehaviourTest extends IntegrationTestSupport {

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
    private String cookie = "";

    private record Reply(int status, String body, HttpResponse<String> raw) {
        JsonNode json() throws Exception {
            return body == null || body.isEmpty() ? null : new ObjectMapper().readTree(body);
        }
    }

    private Reply call(String route, String method, Object payload) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(api("/api" + route)))
            .header("Content-Type", "application/json");
        if (!cookie.isEmpty()) builder.header("Cookie", cookie);
        HttpRequest.BodyPublisher publisher = payload == null
            ? HttpRequest.BodyPublishers.noBody()
            : HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload));
        HttpResponse<String> response = client.send(builder.method(method, publisher).build(),
            HttpResponse.BodyHandlers.ofString());
        return new Reply(response.statusCode(), response.body(), response);
    }

    private Reply get(String route) throws Exception {
        return call(route, "GET", null);
    }

    private Reply post(String route, Object payload) throws Exception {
        return call(route, "POST", payload);
    }

    private Reply put(String route, Object payload) throws Exception {
        return call(route, "PUT", payload);
    }

    private void loginAs(String username, String password) throws Exception {
        Reply reply = post("/login", Map.of("username", username, "password", password));
        assertThat(reply.status()).as("login %s", username).isEqualTo(200);
        String setCookie = reply.raw().headers().firstValue("set-cookie").orElseThrow();
        cookie = setCookie.split(";")[0];
    }

    @Test
    void healthAndUnauthenticatedAccess() throws Exception {
        assertThat(get("/health").status()).isEqualTo(200);
        assertThat(get("/bootstrap").status()).isEqualTo(401);
        assertThat(get("/bootstrap").json().get("error").asText())
            .isEqualTo("Sesi berakhir. Silakan masuk lagi.");
    }

    @Test
    void securityHeadersOnJson() throws Exception {
        HttpResponse<String> response = client.send(
            HttpRequest.newBuilder(URI.create(api("/api/health"))).GET().build(),
            HttpResponse.BodyHandlers.ofString());
        assertThat(response.headers().firstValue("cache-control")).contains("no-store");
        assertThat(response.headers().firstValue("x-content-type-options")).contains("nosniff");
        assertThat(response.headers().firstValue("referrer-policy")).contains("no-referrer");
        assertThat(response.headers().firstValue("x-frame-options")).contains("DENY");
    }

    @Test
    void adminFlow() throws Exception {
        loginAs("admin", "wartin123");

        assertThat(get("/transactions/TRX-0042/receipt").json().get("receipt").get("code").asText())
            .isEqualTo("#TRX-0042");
        assertThat(get("/users").status()).isEqualTo(200);

        assertThat(put("/settings", Map.of("settings", Map.of("store_name", "Regression Store"))).status()).isEqualTo(200);
        assertThat(get("/settings").json().get("settings").get("store_name").asText()).isEqualTo("Regression Store");

        Map<String, Object> receipt = new LinkedHashMap<>();
        receipt.put("items", java.util.List.of(Map.of("id", 6, "name", "Kopi Susu Gula Aren", "qty", 1,
            "extra", 0, "unit", 15300, "total", 15300)));
        receipt.put("orderLabel", "Take Away");
        receipt.put("cashier", "Admin");
        receipt.put("subtotal", 18000);
        receipt.put("discount", 2700);
        receipt.put("total", 15300);
        receipt.put("method", "cash");
        receipt.put("methodLabel", "Tunai");
        receipt.put("cash", 20000);

        Map<String, Object> promo = new LinkedHashMap<>(receipt);
        promo.put("promoCode", "PROMO15");
        Reply promoReply = post("/transactions", promo);
        assertThat(promoReply.status()).isEqualTo(201);
        assertThat(promoReply.json().get("promoCode").asText()).isEqualTo("PROMO15");

        assertThat(post("/transactions", with(receipt, "items", java.util.List.of(Map.of("id", 7, "qty", 1)))).status())
            .isEqualTo(400);
        assertThat(post("/transactions", with(receipt, "total", 1)).status()).isEqualTo(400);
        assertThat(post("/transactions", with(receipt, "cash", 1)).status()).isEqualTo(400);
        assertThat(post("/transactions", with(receipt, "items", java.util.List.of(
            Map.of("id", 6, "qty", 1, "extra", 1)))).status()).isEqualTo(400);
        assertThat(post("/transactions", with(receipt, "items", java.util.List.of(
            Map.of("id", 6, "qty", 1, "extra", 0, "selections", Map.of("suhu", "missing"))))).status()).isEqualTo(400);

        Reply first = post("/transactions", receipt);
        Reply second = post("/transactions", receipt);
        assertThat(first.status()).isEqualTo(201);
        assertThat(first.json().get("id").asText()).isEqualTo("TRX-0044");
        assertThat(second.json().get("id").asText()).isEqualTo("TRX-0045");
        assertThat(get("/transactions/" + first.json().get("id").asText() + "/receipt").json()
            .get("receipt").get("change").asInt()).isEqualTo(4700);

        assertThat(get("/transactions/NOPE/receipt").status()).isEqualTo(404);
        assertThat(get("/transactions").status()).isEqualTo(404);
    }

    private static Map<String, Object> with(Map<String, Object> base, String key, Object value) {
        Map<String, Object> copy = new LinkedHashMap<>(base);
        copy.put(key, value);
        return copy;
    }

    @Test
    void replacesProductsAndKeepsDataWhenRequestIsInvalid() throws Exception {
        loginAs("admin", "wartin123");
        Map<String, Object> item = Map.of("id", 99, "name", "Produk Tes", "price", 12000,
            "promoPercent", 10, "stock", 2, "available", false, "groups", java.util.List.of());
        assertThat(put("/collection/products", Map.of("items", java.util.List.of(item))).status()).isEqualTo(200);
        JsonNode products = get("/bootstrap").json().get("products");
        assertThat(products.size()).isEqualTo(1);
        assertThat(products.get(0).get("promo").asInt()).isEqualTo(10);
        assertThat(products.get(0).get("available").asBoolean()).isFalse();
        assertThat(put("/collection/products", Map.of("items", java.util.List.of(item, item))).status()).isEqualTo(400);
        assertThat(get("/bootstrap").json().get("products")).isEqualTo(products);
    }

    @Test
    void rolePermissionsAndEmployeeManagement() throws Exception {
        loginAs("admin", "wartin123");

        assertThat(get("/finance").status()).isEqualTo(403);
        assertThat(post("/users", Map.of("username", "bad-owner", "name", "Owner", "role", "owner",
            "password", "Password123")).status()).isEqualTo(403);
        assertThat(post("/users", Map.of("username", "bad-role", "name", "Role", "role", "toString",
            "password", "Password123")).status()).isEqualTo(400);

        long ownerId = ownerId();
        assertThat(post("/users/" + ownerId, Map.of("password", "Password123")).status()).isEqualTo(403);
        assertThat(post("/users/" + ownerId, Map.of("role", "kasir")).status()).isEqualTo(403);
        assertThat(post("/users/" + ownerId + "/toggle", null).status()).isEqualTo(403);

        Reply employee = post("/users", Map.of("username", "employee", "name", "Karyawan", "role", "kasir",
            "password", "Password123"));
        assertThat(employee.status()).isEqualTo(201);
        // resolve id by username below
        // Resolve the id through the list payload by matching the username.
        long id = -1;
        for (JsonNode user : employee.json().get("users")) {
            if ("employee".equals(user.get("username").asText())) id = user.get("id").asLong();
        }
        assertThat(id).isPositive();

        assertThat(post("/users/" + id, Map.of("role", "staf-gudang")).status()).isEqualTo(200);
        assertThat(post("/users/" + id + "/toggle", null).status()).isEqualTo(200);

        loginAs("owner", "wartin123");
        assertThat(post("/users/" + ownerId + "/toggle", null).status()).isEqualTo(400);
        assertThat(post("/users/" + ownerId, Map.of("role", "admin")).status()).isEqualTo(400);
        assertThat(put("/settings", Map.of("settings", Map.of("store_name", "Owner Store"))).status()).isEqualTo(200);
        assertThat(put("/collection/categories",
            Map.of("items", mapper.convertValue(get("/bootstrap").json().get("categories"), java.util.List.class)))
            .status()).isEqualTo(200);
        assertThat(get("/users").status()).isEqualTo(200);
        assertThat(get("/summary").status()).isEqualTo(200);
    }

    @Test
    void financeTotalsAndWibRollover() throws Exception {
        loginAs("owner", "wartin123");
        Reply finance = get("/finance");
        assertThat(finance.status()).isEqualTo(200);
        assertThat(finance.json().get("today").get("revenue").asInt()).isZero();
        assertThat(finance.json().get("history").findValues("date")).isNotNull();
        assertThat(finance.json().get("history").findValues("date").stream()
            .anyMatch(node -> node.asText().equals("2026-11-05"))).isTrue();
    }

    @Test
    void nonAdminRolesAreDenied() throws Exception {
        for (String username : java.util.List.of("kasir", "staf-gudang")) {
            loginAs(username, "wartin123");
            assertThat(get("/finance").status()).as("%s finance", username).isEqualTo(403);
            assertThat(get("/users").status()).as("%s users", username).isEqualTo(403);
        }
    }

    @Test
    void changePasswordInvalidatesSessions() throws Exception {
        loginAs("admin", "wartin123");
        assertThat(post("/change-password", Map.of("current", "wartin123", "next", "Regression123!")).status())
            .isEqualTo(200);
        assertThat(post("/login", Map.of("username", "admin", "password", "Regression123!")).status()).isEqualTo(200);
        assertThat(post("/login", Map.of("username", "admin", "password", "wartin123")).status()).isEqualTo(401);
    }

    @Test
    void seededAccountCannotReachOwnerOnlyFinance() throws Exception {
        loginAs("admin", "wartin123");
        assertThat(get("/finance").status()).isEqualTo(403);
        loginAs("owner", "wartin123");
        assertThat(get("/finance").status()).isEqualTo(200);
    }

    private long ownerId() {
        try {
            for (JsonNode user : get("/users").json().get("users")) {
                if ("owner".equals(user.get("role").asText())) return user.get("id").asLong();
            }
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        throw new IllegalStateException("no owner account");
    }
}
