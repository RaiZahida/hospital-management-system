import java.util.List;

// Answers "How much is my bill?" for the chatbot
public class BillReply {
    private final List<Patient> patients;
    private final BillingControl billing;

    public BillReply(List<Patient> patients, BillingControl billing) {
        this.patients = patients;
        this.billing = billing;
    }

    // The bill is given only to the phone number the patient registered with
    public String answer(String phone) {
        Patient patient = findByPhone(localNumber(phone));
        if (patient == null) {
            return "This phone number is not registered. Please contact the reception.";
        }
        List<Bill> bills = billing.findByPatient(patient.getId());
        if (bills.isEmpty()) {
            return "Hello " + patient.getName() + ", you have no bill yet.";
        }
        StringBuilder reply = new StringBuilder("Hello " + patient.getName() + ", here is your bill:");
        for (Bill bill : bills) {
            for (BillItem item : bill.getItems()) {
                reply.append(String.format("%n%s: Rs %,.2f", item.description(), item.amount()));
            }
            if (bill.getDiscount().signum() > 0) {
                reply.append(String.format("%nDiscount: -Rs %,.2f", bill.getDiscount()));
            }
            reply.append(String.format("%nTotal: Rs %,.2f", bill.getTotal()));
            reply.append(bill.isPaid() ? "\nStatus: Paid" : "\nStatus: Not paid");
        }
        return reply.toString();
    }

    private Patient findByPhone(String phone) {
        for (Patient patient : patients) {
            if (patient.getPhone().equals(phone)) return patient;
        }
        return null;
    }

    // WhatsApp sends +923001234567, but patients are saved as 03001234567
    private String localNumber(String phone) {
        String digits = phone == null ? "" : phone.replaceAll("[^0-9]", "");
        return digits.startsWith("92") ? "0" + digits.substring(2) : digits;
    }
}
