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

        Bill bill = makeBill(appointment, age, medicineCharge);
        bills.add(bill);
        billed.add(appointment);
        return bill;
    }

    // Shows what the patient will pay, before the visit. This is not saved as a bill.
    public Bill estimate(Appointment appointment, int age, BigDecimal medicineCharge) {
        return makeBill(appointment, age, medicineCharge);
    }

    private Bill makeBill(Appointment appointment, int age, BigDecimal medicineCharge) {
        List<BillItem> items = new ArrayList<>();
        items.add(new BillItem("Consultation fee", CONSULTATION_FEE));
        if (medicineCharge.signum() > 0) {
            items.add(new BillItem("Medicines", medicineCharge));
        }

        BigDecimal subtotal = items.stream().map(BillItem::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal discount = chooseDiscount(age).calculate(subtotal);

        return new Bill(appointment.getPatientId(), items, discount);
    }

    // Picks the right strategy for this patient
    private DiscountStrategy chooseDiscount(int age) {
        return age >= SENIOR_AGE ? new SeniorDiscount() : new NoDiscount();
    }

    public List<Bill> findByPatient(String patientId) {
        return bills.stream().filter(b -> b.getPatientId().equals(patientId)).toList();
    }
}