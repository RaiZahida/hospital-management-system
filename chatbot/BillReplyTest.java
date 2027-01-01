import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class BillReplyTest {
    private final Patient sakina = new Patient("P002", "Sakina Bibi", 67, "F", "03007654321", "Faisalabad");
    private final VisitRecords visits = new VisitRecords(new BillingControl());
    private final BillReply reply = new BillReply(List.of(sakina), visits);

    private Visit book() {
        Appointment a = new Appointment("P002", new TimeSlot(LocalDateTime.of(2027, 1, 4, 11, 0)),
                Clock.systemDefaultZone());
        return visits.add(sakina, 67, "Dr. Maryam", a, new BigDecimal("100"));
    }

    private Visit makeBill() {
        Visit visit = book();
        visits.finish(visit);
        return visit;
    }

    @Test
    void registeredPhoneGetsTheBill() {
        makeBill();
        String text = reply.answer("03007654321");
        assertTrue(text.contains("Total: Rs 1,280.00"));
        assertTrue(text.contains("Not paid"));
    }

    @Test
    void whatsAppNumberIsRecognised() {
        visits.pay(makeBill());
        assertTrue(reply.answer("whatsapp:+923007654321").contains("Status: Paid"));
    }

    @Test
    void otherPhoneCannotSeeTheBill() {
        makeBill();
        String text = reply.answer("03009999999");
        assertTrue(text.contains("not registered"));
        assertFalse(text.contains("Rs"));
    }

    @Test
    void patientWithoutBillIsTold() {
        assertTrue(reply.answer("03007654321").contains("no appointments or bills yet"));
    }

    @Test
    void bookedPatientSeesTheExpectedBill() {
        book();
        String text = reply.answer("03007654321");
        assertTrue(text.contains("Dr. Maryam, 4 Jan 2027, 11:00 AM"));
        assertTrue(text.contains("Expected total: Rs 1,280.00"));
        assertTrue(text.contains("Status: Booked"));
    }
}
