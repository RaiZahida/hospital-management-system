import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

// Answers "How much is my bill?" and "Show my appointments" for the chatbot
public class BillReply {
    static final String NOT_REGISTERED = "This phone number is not registered. Please contact the reception.";

    private final List<Patient> patients;
    private final VisitRecords visits;

    public BillReply(List<Patient> patients, VisitRecords visits) {
        this.patients = patients;
        this.visits = visits;
    }

    // Given only to the phone number the patient registered with
    public String answer(String phone) {
        Patient patient = findPatient(phone);
        if (patient == null) {
            return NOT_REGISTERED;
        }
        List<Visit> own = visits.findByPatient(patient.getId());
        if (own.isEmpty()) {
            return "Hello " + patient.getName() + ", you have no appointments or bills yet. "
                    + "Tell me your problem and I will show you free times.";
        }
        StringBuilder reply = new StringBuilder("Hello " + patient.getName() + ", here are your appointments and bills:");
        for (Visit visit : own) {
            Bill bill = visits.billFor(visit);
            reply.append("\n\n").append(visit.getDoctor()).append(", ").append(DateTimeFormatter
                    .ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH).format(visit.getAppointment().getSlot().getStart()));
            for (BillItem item : bill.getItems()) {
                reply.append(String.format("\n%s: Rs %,.2f", item.description(), item.amount()));
            }
            if (bill.getDiscount().signum() > 0) {
                reply.append(String.format("\nSenior discount: -Rs %,.2f", bill.getDiscount()));
            }
            reply.append(String.format("\n%s: Rs %,.2f", visit.isDone() ? "Total" : "Expected total", bill.getTotal()));
            reply.append("\nStatus: ").append(status(visit));
        }
        return reply.toString();
    }

    private String status(Visit visit) {
        if (visit.isPaid()) return "Paid";
        return visit.isDone() ? "Not paid. Please pay at the reception." : "Booked. You pay after the visit.";
    }

    Patient findPatient(String phone) {
        String number = localNumber(phone);
        for (Patient patient : patients) {
            if (patient.getPhone().equals(number)) return patient;
        }
        return null;
    }

    // WhatsApp sends +923001234567, but patients are saved as 03001234567
    private String localNumber(String phone) {
        String digits = phone == null ? "" : phone.replaceAll("[^0-9]", "");
        return digits.startsWith("92") ? "0" + digits.substring(2) : digits;
    }
}
