import java.math.BigDecimal;
import java.util.List;

// One bill for one patient
public class Bill {
    private final String patientId;
    private final List<BillItem> items;
    private final BigDecimal discount;
    private boolean paid = false;

    public Bill(String patientId, List<BillItem> items, BigDecimal discount) {
        if (patientId == null || patientId.isBlank()) {
            throw new IllegalArgumentException("Patient ID is required");
        }
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Bill needs at least one item");
        }
        this.patientId = patientId;
        this.items = List.copyOf(items);
        this.discount = discount;
    }

    // Adds up all the items
    public BigDecimal getSubtotal() {
        BigDecimal sum = BigDecimal.ZERO;
        for (BillItem item : items) {
            sum = sum.add(item.amount());
        }
        return sum;
    }

    public BigDecimal getTotal() {
        return getSubtotal().subtract(discount);
    }

    public void markPaid() {
        if (paid) {
            throw new IllegalStateException("Bill is already paid");
        }
        paid = true;
    }

    public String getPatientId() { return patientId; }
    public List<BillItem> getItems() { return items; }
    public BigDecimal getDiscount() { return discount; }
    public boolean isPaid() { return paid; }
}
