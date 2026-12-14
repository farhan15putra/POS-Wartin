package id.wartin.pos.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import id.wartin.pos.rules.PosModels.Ingredient;
import id.wartin.pos.rules.PosModels.Line;
import id.wartin.pos.rules.PosModels.Product;
import id.wartin.pos.rules.PosModels.Promo;
import id.wartin.pos.rules.PosModels.Totals;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The parity gate between the Java port and src/lib/pos-rules.js.
 *
 * <p>Every expectation in pos-vectors.json was produced by executing the original JavaScript
 * module (see scripts/gen-pos-vectors.mjs), so a regression here means the pricing behaved
 * differently than the running frontend expects. Do not edit the JSON by hand: regenerate it.
 */
class PosRulesParityTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final double EPSILON = 1e-9;

    private static JsonNode vectors() throws Exception {
        try (InputStream in = PosRulesParityTest.class.getResourceAsStream("/pos-vectors.json")) {
            assertThat(in).as("pos-vectors.json on the test classpath").isNotNull();
            return JSON.readTree(in);
        }
    }

    private static Product product(JsonNode node) throws Exception {
        return JSON.treeToValue(node, Product.class);
    }

    private static Line line(JsonNode node) throws Exception {
        // The JS fixtures are products with qty/extra bolted on, exactly like app.js builds them.
        Product product = JSON.treeToValue(node, Product.class);
        double qty = node.path("qty").asDouble(0);
        double extra = node.path("extra").asDouble(0);
        return Line.of(product, qty, extra);
    }

    private static List<Ingredient> ingredients(JsonNode node) throws Exception {
        List<Ingredient> list = new ArrayList<>();
        for (JsonNode item : node) list.add(JSON.treeToValue(item, Ingredient.class));
        return list;
    }

    @Test
    @DisplayName("basePrice / lineUnit / lineTotal match pos-rules.js")
    void basePriceMatches() throws Exception {
        JsonNode cases = vectors().get("basePriceCases");
        assertThat(cases).isNotEmpty();
        for (JsonNode testCase : cases) {
            Line line = line(testCase.get("line"));
            assertThat(PosRules.basePrice(line))
                .as("basePrice for %s", testCase.get("line"))
                .isCloseTo(testCase.get("basePrice").asDouble(), within(EPSILON));
            assertThat(PosRules.lineUnit(line))
                .as("lineUnit for %s", testCase.get("line"))
                .isCloseTo(testCase.get("lineUnit").asDouble(), within(EPSILON));
            assertThat(PosRules.lineTotal(line))
                .as("lineTotal for %s", testCase.get("line"))
                .isCloseTo(testCase.get("lineTotal").asDouble(), within(EPSILON));
        }
    }

    @Test
    @DisplayName("isPromoActive matches pos-rules.js, including null promos")
    void promoActiveMatches() throws Exception {
        for (JsonNode testCase : vectors().get("promoCases")) {
            JsonNode promoNode = testCase.get("promo");
            Promo promo = promoNode == null || promoNode.isNull() ? null : JSON.treeToValue(promoNode, Promo.class);
            assertThat(PosRules.isPromoActive(promo))
                .as("isPromoActive(%s)", testCase.get("name").asText())
                .isEqualTo(testCase.get("active").asBoolean());
        }
    }

    @Test
    @DisplayName("orderTotals matches pos-rules.js for every order/promo combination")
    void orderTotalsMatches() throws Exception {
        JsonNode cases = vectors().get("orderTotalsVectors");
        assertThat(cases.size()).as("number of order/promo combinations").isGreaterThan(100);
        for (JsonNode testCase : cases) {
            String label = testCase.get("order").asText() + " + " + testCase.get("promo").asText();

            List<Line> lines = new ArrayList<>();
            for (JsonNode lineNode : testCase.get("lines")) lines.add(line(lineNode));

            Promo promo = resolvePromo(testCase.get("promo").asText());

            Totals actual = PosRules.orderTotals(lines, promo);
            JsonNode expected = testCase.get("expected");

            assertThat(actual.subtotal()).as("subtotal of %s", label).isCloseTo(expected.get("subtotal").asDouble(), within(EPSILON));
            assertThat(actual.menuTotal()).as("menuTotal of %s", label).isCloseTo(expected.get("menuTotal").asDouble(), within(EPSILON));
            assertThat(actual.menuDiscount()).as("menuDiscount of %s", label).isCloseTo(expected.get("menuDiscount").asDouble(), within(EPSILON));
            assertThat(actual.promoDiscount()).as("promoDiscount of %s", label).isCloseTo(expected.get("promoDiscount").asDouble(), within(EPSILON));
            assertThat(actual.total()).as("total of %s", label).isCloseTo(expected.get("total").asDouble(), within(EPSILON));
            assertThat(actual.discount()).as("discount of %s", label).isCloseTo(expected.get("discount").asDouble(), within(EPSILON));

            // Per-line breakdown, which POST /api/transactions stores on the receipt.
            JsonNode perLine = testCase.get("perLine");
            for (int i = 0; i < lines.size(); i++) {
                assertThat(PosRules.basePrice(lines.get(i))).as("perLine[%d].basePrice of %s", i, label)
                    .isCloseTo(perLine.get(i).get("basePrice").asDouble(), within(EPSILON));
                assertThat(PosRules.lineUnit(lines.get(i))).as("perLine[%d].lineUnit of %s", i, label)
                    .isCloseTo(perLine.get(i).get("lineUnit").asDouble(), within(EPSILON));
                assertThat(PosRules.lineTotal(lines.get(i))).as("perLine[%d].lineTotal of %s", i, label)
                    .isCloseTo(perLine.get(i).get("lineTotal").asDouble(), within(EPSILON));
            }
        }
    }

    /** The generator refers to promos by name; rebuild them here so the test stays declarative. */
    private static Promo resolvePromo(String name) {
        return switch (name) {
            case "none" -> null;
            case "promo15Coffee" -> new Promo(1, "PROMO15", "Promo Kopi Sore", "percent", 15.0, "Kopi Susu Gula Aren", 0.0, true, null, null);
            case "hemat5k" -> new Promo(2, "HEMAT5K", "Potongan Rp 5.000", "amount", 5000.0, "Semua Menu", 30000.0, true, null, null);
            case "paketDuoMinuman" -> new Promo(3, "PAKETDUO", "Paket Duo Minuman", "percent", 20.0, "Minuman", 0.0, false, null, null);
            case "allMenuPercent20" -> new Promo(9, "ALL20", "All 20", "percent", 20.0, "Semua Menu", 0.0, true, null, null);
            case "allMenuPercent100" -> new Promo(10, "ALL100", "All 100", "percent", 100.0, "Semua Menu", 0.0, true, null, null);
            case "allMenuAmount1000" -> new Promo(11, "ALL1K", "All 1000", "amount", 1000.0, "Semua Menu", 0.0, true, null, null);
            case "makananPercent10" -> new Promo(12, "MKN10", "Makanan 10", "percent", 10.0, "makanan", 0.0, true, null, null);
            case "minMin100k" -> new Promo(13, "MIN100K", "Min 100k", "percent", 10.0, "Semua Menu", 100000.0, true, null, null);
            case "amountOverGross" -> new Promo(14, "OVER", "Over", "amount", 999999.0, "Semua Menu", 0.0, true, null, null);
            case "negativeValue" -> new Promo(15, "NEG", "Neg", "percent", -10.0, "Semua Menu", 0.0, true, null, null);
            case "aboveHundredValue" -> new Promo(16, "BIGH", "Big", "percent", 250.0, "Semua Menu", 0.0, true, null, null);
            case "unknownScope" -> new Promo(17, "NONE", "None", "percent", 50.0, "Tidak Ada", 0.0, true, null, null);
            default -> throw new IllegalArgumentException("unknown promo fixture: " + name);
        };
    }

    @Test
    @DisplayName("productAvailable matches pos-rules.js, including the BHK-019 tea rule")
    void productAvailableMatches() throws Exception {
        JsonNode cases = vectors().get("availabilityCases");
        assertThat(cases).isNotEmpty();
        for (JsonNode testCase : cases) {
            JsonNode productNode = testCase.get("product");
            Product product = productNode == null || productNode.isNull() ? null : product(productNode);
            List<Ingredient> stock = ingredients(testCase.get("ingredients"));
            assertThat(PosRules.productAvailable(product, stock))
                .as("productAvailable(%s, %s)", productNode, testCase.get("ingredients"))
                .isEqualTo(testCase.get("available").asBoolean());
        }
    }

    @Test
    @DisplayName("nextTransactionNumber matches pos-rules.js")
    void nextTransactionNumberMatches() throws Exception {
        for (JsonNode testCase : vectors().get("sequenceCases")) {
            List<String> ids = new ArrayList<>();
            for (JsonNode id : testCase.get("ids")) ids.add(id.asText());
            assertThat(PosRules.nextTransactionNumber(ids))
                .as("nextTransactionNumber(%s)", ids)
                .isEqualTo(testCase.get("next").asInt());
        }
    }

    @Test
    @DisplayName("dateKey matches pos-rules.js for both accepted formats")
    void dateKeyMatches() throws Exception {
        for (JsonNode testCase : vectors().get("dateKeyCases")) {
            String value = testCase.get("value") == null || testCase.get("value").isNull() ? null : testCase.get("value").asText();
            assertThat(WartinDates.dateKey(value))
                .as("dateKey(%s)", value)
                .isEqualTo(testCase.get("key").asText());
        }
    }

    @Test
    @DisplayName("receiptSummary matches the shape pos-rules.js returns")
    void receiptSummaryMatches() throws Exception {
        for (JsonNode testCase : vectors().get("receiptSummaryCases")) {
            JsonNode row = testCase.get("row");
            JsonNode expected = testCase.get("expected");
            var actual = PosRules.receiptSummary(
                row.path("id").asText(""),
                text(row, "date"),
                text(row, "time"),
                text(row, "customer"),
                text(row, "cashier"),
                row.path("total").asDouble(0),
                text(row, "method"),
                text(row, "status"));

            assertThat(actual.code()).isEqualTo(expected.path("code").asText());
            assertThat(actual.date()).isEqualTo(text(expected, "date"));
            assertThat(actual.time()).isEqualTo(text(expected, "time"));
            assertThat(actual.orderLabel()).isEqualTo(text(expected, "orderLabel"));
            assertThat(actual.cashier()).isEqualTo(text(expected, "cashier"));
            assertThat(actual.items()).isEmpty();
            assertThat(actual.subtotal()).isCloseTo(expected.path("subtotal").asDouble(), within(EPSILON));
            assertThat(actual.discount()).isCloseTo(expected.path("discount").asDouble(), within(EPSILON));
            assertThat(actual.total()).isCloseTo(expected.path("total").asDouble(), within(EPSILON));
            assertThat(actual.method()).isEqualTo(text(expected, "method"));
            assertThat(actual.methodLabel()).isEqualTo(text(expected, "methodLabel"));
            assertThat(actual.cash()).isCloseTo(expected.path("cash").asDouble(), within(EPSILON));
            assertThat(actual.change()).isCloseTo(expected.path("change").asDouble(), within(EPSILON));
            assertThat(actual.summaryOnly()).isTrue();
            assertThat(actual.status()).isEqualTo(text(expected, "status"));
        }
    }

    /** JS leaves missing keys out of JSON; Jackson's tree path returns MissingNode for them. */
    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? "" : value.asText();
    }
}
