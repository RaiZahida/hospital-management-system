import java.math.BigDecimal;

// One line on the bill, for example "Consultation fee" and 1500
public record BillItem(String description, BigDecimal amount) {
    public BillItem {
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Description is required");
        }
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Amount must be more than zero");
        }
    }
}