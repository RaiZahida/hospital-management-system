import java.util.ArrayList;
import java.util.List;

public class PharmacistAlert implements StockObserver {
    private final List<String> messages = new ArrayList<>();

    @Override
    public void onLowStock(Medicine medicine) {
        messages.add("Low stock: " + medicine.getName() + " (" + medicine.getStockQuantity() + " left)");
    }

    public List<String> getMessages() {
        return List.copyOf(messages);
    }
}
