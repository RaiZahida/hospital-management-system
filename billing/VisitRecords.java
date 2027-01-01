import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// Takes every visit through the same steps: booked, visit done (bill is made), paid
public class VisitRecords {
    private final BillingControl billing;
    private final List<Visit> visits = new ArrayList<>();

    public VisitRecords(BillingControl billing) {
        this.billing = billing;
    }

    public Visit add(Patient patient, int age, String doctor, Appointment appointment, BigDecimal medicines) {
        Visit visit = new Visit(patient, age, doctor, appointment, medicines);
        visits.add(visit);
        return visit;
    }

    // The doctor has seen the patient, so the bill is made at the same time
    public void finish(Visit visit) {
        visit.getAppointment().complete();
        visit.setBill(billing.generate(visit.getAppointment(), visit.getAge(), visit.getMedicines()));
    }

    public void pay(Visit visit) {
        if (!visit.isDone()) {
            throw new IllegalStateException("The bill is made after the visit");
        }
        visit.getBill().markPaid();
    }

    // The real bill after the visit. Before the visit, what the patient should expect to pay.
    public Bill billFor(Visit visit) {
        return visit.isDone() ? visit.getBill()
                : billing.estimate(visit.getAppointment(), visit.getAge(), visit.getMedicines());
    }

    public List<Visit> getAll() { return Collections.unmodifiableList(visits); }

    public List<Visit> findByPatient(String patientId) {
        return visits.stream().filter(v -> v.getPatient().getId().equals(patientId)).toList();
    }
}
