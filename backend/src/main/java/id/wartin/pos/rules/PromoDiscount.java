package id.wartin.pos.rules;

import static id.wartin.pos.rules.Rupiah.toDouble;

import id.wartin.pos.rules.PosModels.Line;
import id.wartin.pos.rules.PosModels.Promo;
import java.util.List;

interface DiscountPolicy {
    double additionalDiscount(List<Line> lines);
}

abstract class PromoDiscount implements DiscountPolicy {
    protected final double value;

    private PromoDiscount(double value) {
        this.value = value;
    }

    static DiscountPolicy from(Promo promo) {
        double value = toDouble(promo.value());
        return "amount".equals(promo.type()) ? new Amount(value) : new Percent(value);
    }

    @Override
    public final double additionalDiscount(List<Line> lines) {
        return Math.max(0, calculate(lines));
    }

    protected abstract double calculate(List<Line> lines);

    private static final class Amount extends PromoDiscount {
        private Amount(double value) {
            super(value);
        }

        @Override
        protected double calculate(List<Line> lines) {
            double gross = 0;
            double net = 0;
            for (Line line : lines) {
                gross += (toDouble(line.price()) + toDouble(line.extra())) * line.qty();
                net += PosRules.lineTotal(line);
            }
            return Math.min(value, gross) - (gross - net);
        }
    }

    private static final class Percent extends PromoDiscount {
        private Percent(double value) {
            super(Math.min(100, Math.max(0, value)));
        }

        @Override
        protected double calculate(List<Line> lines) {
            double discount = 0;
            for (Line line : lines) {
                double price = toDouble(line.price());
                double perUnit = Math.max(0, PosRules.jsRound(price * value / 100) - (price - PosRules.basePrice(line)));
                discount += perUnit * line.qty();
            }
            return discount;
        }
    }
}
