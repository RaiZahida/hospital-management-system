import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class BillReplyTest {
    private final BillingControl billing = new BillingControl();
    private final BillReply reply = new BillReply(
            List.of(new Patient("P002", "Sakina Bibi", 67, "F", "03007654321", "Faisalabad")), billing);

    private Bill makeBill() {
        Appointment a = new Appointment("P002", new TimeSlot(LocalDateTime.of(2027, 1, 4, 11, 0)),
                Clock.systemDefaultZone());
        a.complete();
        return billing.generate(a, 67, new BigDecimal("100"));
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
        makeBill().markPaid();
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
        assertTrue(reply.answer("03007654321").contains("no bill yet"));
    }
}
