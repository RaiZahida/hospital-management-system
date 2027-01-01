import java.math.BigDecimal;

// Normal patients pay the full amount
public class NoDiscount implements DiscountStrategy {
    @Override
    public BigDecimal calculate(BigDecimal subtotal) {
        return BigDecimal.ZERO;
    }
}