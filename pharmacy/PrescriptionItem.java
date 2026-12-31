public class PrescriptionItem {
    private final Medicine medicine;
    private final String dose;
    private final int quantity;
    private boolean dispensed;

    public PrescriptionItem(Medicine medicine, String dose, int quantity) {
        if (medicine == null || quantity <= 0) {
            throw new IllegalArgumentException("Medicine and quantity are required");
        }
        this.medicine = medicine;
        this.dose = dose;
        this.quantity = quantity;
    }

    public void markDispensed() {
        if (dispensed) {
            throw new IllegalStateException("Item is already dispensed");
        }
        dispensed = true;
    }

    public Medicine getMedicine() {
        return medicine;
    }

    public String getDose() {
        return dose;
    }

    public int getQuantity() {
        return quantity;
    }

    public boolean isDispensed() {
        return dispensed;
    }
}
