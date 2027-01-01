import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

// UC-04: makes bills for completed appointments
public class BillingControl {
    private static final BigDecimal CONSULTATION_FEE = new BigDecimal("1500");
    private static final int SENIOR_AGE = 60;

    private final List<Bill> bills = new ArrayList<>();
    private final List<Appointment> billed = new ArrayList<>();

    public Bill generate(Appointment appointment, int age, BigDecimal medicineCharge) {
        if (appointment == null || !(appointment.getState() instanceof CompletedState)) {
            throw new IllegalStateException("Only a completed appointment can be billed");
        }
        if (billed.contains(appointment)) {
            throw new IllegalStateException("This appointment is already billed");
        }

        List<BillItem> items = new ArrayList<>();
        items.add(new BillItem("Consultation fee", CONSULTATION_FEE));
        if (medicineCharge.signum() > 0) {
            items.add(new BillItem("Medicines", medicineCharge));
        }

        BigDecimal subtotal = items.stream().map(BillItem::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal discount = chooseDiscount(age).calculate(subtotal);

        Bill bill = new Bill(appointment.getPatientId(), items, discount);
        bills.add(bill);
        billed.add(appointment);
        return bill;
    }

    // Picks the right strategy for this patient
    private DiscountStrategy chooseDiscount(int age) {
        return age >= SENIOR_AGE ? new SeniorDiscount() : new NoDiscount();
    }

    public List<Bill> findByPatient(String patientId) {
        return bills.stream().filter(b -> b.getPatientId().equals(patientId)).toList();
    }
}