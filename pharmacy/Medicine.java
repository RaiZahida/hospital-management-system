import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class Medicine {
    private final String medicineId;
    private final String name;
    private final BigDecimal unitPrice;
    private final int reorderLevel;
    private final LocalDate expiryDate;
    private final List<StockObserver> observers = new ArrayList<>();
    private int stockQuantity;

    public Medicine(String medicineId, String name, BigDecimal unitPrice,
            int stockQuantity, int reorderLevel, LocalDate expiryDate) {
        this.medicineId = medicineId;
        this.name = name;
        this.unitPrice = unitPrice;
        this.stockQuantity = stockQuantity;
        this.reorderLevel = reorderLevel;
        this.expiryDate = expiryDate;
    }

    public void attach(StockObserver observer) {
        observers.add(observer);
    }

    public void detach(StockObserver observer) {
        observers.remove(observer);
    }

    public boolean isExpired(LocalDate today) {
        return today.isAfter(expiryDate);
    }

    public boolean isLowStock() {
        return stockQuantity <= reorderLevel;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public boolean canSupply(int quantity) {
        return quantity <= stockQuantity;
    }

    public void reduceStock(int quantity) {
        if (quantity <= 0 || !canSupply(quantity)) {
            throw new IllegalArgumentException("Invalid quantity");
        }
        stockQuantity -= quantity;
        if (stockQuantity <= reorderLevel) {
            notifyObservers();
        }
    }

    private void notifyObservers() {
        for (StockObserver observer : observers) {
            observer.onLowStock(this);
        }
    }

    public String getMedicineId() {
        return medicineId;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public int getStockQuantity() {
        return stockQuantity;
    }
}
