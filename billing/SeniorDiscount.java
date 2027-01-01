import java.math.BigDecimal;
import java.math.RoundingMode;

// Patients aged 60 or older get 20% off
public class SeniorDiscount implements DiscountStrategy {
    private static final BigDecimal RATE = new BigDecimal("0.20");

    @Override
    public BigDecimal calculate(BigDecimal subtotal) {
        return subtotal.multiply(RATE).setScale(2, RoundingMode.HALF_UP);
    }
}