import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.*;
import org.junit.jupiter.api.Test;

class VisitRecordsTest {
    private final BillingControl billing = new BillingControl();
    private final VisitRecords visits = new VisitRecords(billing);
    private final Visit visit = visits.add(
            new Patient("P002", "Sakina Bibi", 67, "F", "03007654321", "Faisalabad"), 67, "Dr. Maryam",
            new Appointment("P002", new TimeSlot(LocalDateTime.of(2027, 1, 4, 11, 0)), Clock.systemDefaultZone()),
            new BigDecimal("100"));

    @Test
    void expectedBillIsShownBeforeTheVisitButNotSaved() {
        assertEquals(0, new BigDecimal("1280").compareTo(visits.billFor(visit).getTotal()));
        assertFalse(visit.isDone());
        assertTrue(billing.findByPatient("P002").isEmpty());
    }

    @Test
    void billIsMadeWhenTheVisitIsDone() {
        visits.finish(visit);
        assertTrue(visit.isDone());
        assertFalse(visit.isPaid());
        assertEquals(1, billing.findByPatient("P002").size());
    }

    @Test
    void visitCannotBeFinishedTwice() {
        visits.finish(visit);
        assertThrows(IllegalStateException.class, () -> visits.finish(visit));
        assertEquals(1, billing.findByPatient("P002").size());
    }

    @Test
    void patientPaysOnlyAfterTheVisit() {
        assertThrows(IllegalStateException.class, () -> visits.pay(visit));
        visits.finish(visit);
        visits.pay(visit);
        assertTrue(visit.isPaid());
    }

    @Test
    void patientSeesOnlyTheirOwnVisits() {
        assertEquals(1, visits.findByPatient("P002").size());
        assertTrue(visits.findByPatient("P001").isEmpty());
    }
}
