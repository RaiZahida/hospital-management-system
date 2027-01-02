import java.math.BigDecimal;

// One patient's visit: the appointment, the medicines and, after the visit, the bill
public class Visit {
    private final Patient patient;
    private final int age;
    private final String doctor;
    private final Appointment appointment;
    private BigDecimal medicines;
    private Bill bill;

    public Visit(Patient patient, int age, String doctor, Appointment appointment, BigDecimal medicines) {
        this.patient = patient;
        this.age = age;
        this.doctor = doctor;
        this.appointment = appointment;
        this.medicines = medicines;
    }

    void setBill(Bill bill) { this.bill = bill; }

    // The pharmacy adds its charge here, before the bill is made
    public void addMedicines(BigDecimal charge) {
        if (bill != null) {
            throw new IllegalStateException("The bill is already made");
        }
        medicines = medicines.add(charge);
    }

    public Patient getPatient() { return patient; }
    public int getAge() { return age; }
    public String getDoctor() { return doctor; }
    public Appointment getAppointment() { return appointment; }
    public BigDecimal getMedicines() { return medicines; }

    // The flow is: booked, then visit done (the bill is ready), then paid
    public boolean isDone() { return bill != null; }
    public boolean isPaid() { return bill != null && bill.isPaid(); }
    public Bill getBill() { return bill; }
}
