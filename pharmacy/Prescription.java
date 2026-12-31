import java.time.LocalDate;
import java.util.List;

public class Prescription {
    private final String prescriptionId;
    private final String patientId;
    private final LocalDate date;
    private final List<PrescriptionItem> items;

    public Prescription(String prescriptionId, String patientId, LocalDate date, List<PrescriptionItem> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Prescription needs at least one item");
        }
        this.prescriptionId = prescriptionId;
        this.patientId = patientId;
        this.date = date;
        this.items = List.copyOf(items);
    }

    public List<PrescriptionItem> getPendingItems() {
        return items.stream()
                .filter(i -> !i.isDispensed())
                .toList();
    }

    public String getStatus() {
        int pending = getPendingItems().size();
        if (pending == 0) {
            return "Dispensed";
        }
        return pending == items.size() ? "Pending" : "Partly dispensed";
    }

    public String getPrescriptionId() {
        return prescriptionId;
    }

    public String getPatientId() {
        return patientId;
    }

    public LocalDate getDate() {
        return date;
    }
}
