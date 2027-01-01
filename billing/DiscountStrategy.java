import java.math.BigDecimal;

// The rule every discount must follow (Strategy pattern)
public interface DiscountStrategy {
    BigDecimal calculate(BigDecimal subtotal);
}