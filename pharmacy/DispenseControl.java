import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class DispenseControl {
    private final Clock clock;
    private final List<Prescription> prescriptions = new ArrayList<>();

    public DispenseControl(Clock clock) {
        this.clock = clock;
    }

    public void addPrescription(Prescription prescription) {
        prescriptions.add(prescription);
    }

    public List<Prescription> findPending(String patientId) {
        if (patientId == null || patientId.isBlank()) {
            throw new IllegalArgumentException("Patient ID is required");
        }
        return prescriptions.stream()
                .filter(p -> p.getPatientId().equals(patientId) && !p.getPendingItems().isEmpty())
                .toList();
    }

    public DispenseResult dispense(Prescription prescription) {
        if (prescription == null || prescription.getPendingItems().isEmpty()) {
            throw new IllegalStateException("No pending items to dispense");
        }
        LocalDate today = LocalDate.now(clock);
        List<PrescriptionItem> given = new ArrayList<>();
        List<String> notGiven = new ArrayList<>();
        BigDecimal charge = BigDecimal.ZERO;

        for (PrescriptionItem item : prescription.getPendingItems()) {
            Medicine medicine = item.getMedicine();
            if (medicine.isExpired(today)) {
                notGiven.add(medicine.getName() + ": Expired");
            } else if (!medicine.canSupply(item.getQuantity())) {
                notGiven.add(medicine.getName() + ": Not in stock");
            } else {
                medicine.reduceStock(item.getQuantity());
                item.markDispensed();
                given.add(item);
                charge = charge.add(medicine.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
            }
        }
        return new DispenseResult(List.copyOf(given), List.copyOf(notGiven), charge);
    }
}
