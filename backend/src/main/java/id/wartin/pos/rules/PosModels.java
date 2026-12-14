package id.wartin.pos.rules;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/**
 * The shapes src/lib/pos-rules.js operates on. Field names match the JSON the Node backend
 * produces in collections.products.read() / collections.ingredients.read() so the same payloads
 * can be handed to {@link PosRules} unchanged.
 */
public final class PosModels {

    private PosModels() {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Option(String id, String name, Double extraPrice, Boolean isDefault) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Group(String id, String name, String type, Boolean required, List<Option> options) {
        public List<Option> optionsOrEmpty() {
            return options == null ? List.of() : options;
        }

        public boolean requiredFlag() {
            return Boolean.TRUE.equals(required);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Product(
        Integer id,
        String sku,
        String name,
        String category,
        Double price,
        Double promo,
        Double promoPercent,
        Boolean available,
        Double stock,
        String image,
        List<Group> groups,
        List<String> ingredientCodes
    ) {
        public List<Group> groupsOrEmpty() {
            return groups == null ? List.of() : groups;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Ingredient(
        Integer id,
        String code,
        String name,
        String category,
        String unit,
        Double stock,
        Double min,
        String status,
        String updated,
        String updatedTime
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Promo(
        Integer id,
        String code,
        String name,
        String type,
        Double value,
        String scope,
        Double min,
        Boolean active,
        String period,
        Double usage
    ) {}

    /**
     * A line as orderTotals() sees it: the product fields plus the chosen quantity and the
     * validated add-on surcharge. price and extra stay doubles because JS numbers are doubles.
     */
    public record Line(
        Integer id,
        String sku,
        String name,
        String category,
        double price,
        double promoPercent,
        double qty,
        double extra
    ) {
        public static Line of(Product product, double qty, double extra) {
            double percent = product.promoPercent() != null ? product.promoPercent() : (product.promo() != null ? product.promo() : 0);
            return new Line(
                product.id(),
                product.sku(),
                product.name() == null ? "" : product.name(),
                product.category() == null ? "" : product.category(),
                product.price() == null ? 0 : product.price(),
                percent,
                qty,
                extra
            );
        }
    }

    /** The orderTotals() result object. */
    public record Totals(double subtotal, double menuTotal, double menuDiscount, double promoDiscount, double total, double discount) {}
}
