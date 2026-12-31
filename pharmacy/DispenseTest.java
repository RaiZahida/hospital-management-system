import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class DispenseTest {
    private final LocalDate today = LocalDate.of(2027, 1, 4);
    private final Clock clock = Clock.fixed(today.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    private final DispenseControl control = new DispenseControl(clock);

    private Medicine medicine(int stock, LocalDate expiry) {
        return new Medicine("M-1", "Paracetamol", new BigDecimal("5"), stock, 10, expiry);
    }

    private Prescription prescription(Medicine m, int quantity) {
        Prescription p = new Prescription("RX-1", "P-1", today,
                List.of(new PrescriptionItem(m, "1 daily", quantity)));
        control.addPrescription(p);
        return p;
    }

    @Test
    void dispensingReducesStockAndAddsCharge() {
        Medicine m = medicine(50, today.plusDays(30));
        Prescription p = prescription(m, 10);
        DispenseResult result = control.dispense(p);
        assertEquals(40, m.getStockQuantity());
        assertEquals(new BigDecimal("50"), result.charge());
        assertEquals("Dispensed", p.getStatus());
    }

    @Test
    void shortStockKeepsItemPending() {
        Medicine m = medicine(9, today.plusDays(30));
        Prescription p = prescription(m, 10);
        DispenseResult result = control.dispense(p);
        assertEquals(9, m.getStockQuantity());
        assertTrue(result.given().isEmpty());
        assertEquals("Pending", p.getStatus());
    }

    @Test
    void exactStockCanBeGiven() {
        Medicine m = medicine(10, today.plusDays(30));
        control.dispense(prescription(m, 10));
        assertEquals(0, m.getStockQuantity());
    }

    @Test
    void medicineExpiringTodayCanBeGiven() {
        Prescription p = prescription(medicine(50, today), 10);
        assertEquals(1, control.dispense(p).given().size());
    }

    @Test
    void expiredMedicineIsNotGiven() {
        Medicine m = medicine(50, today.minusDays(1));
        DispenseResult result = control.dispense(prescription(m, 10));
        assertEquals(List.of("Paracetamol: Expired"), result.notGiven());
        assertEquals(50, m.getStockQuantity());
    }

    @Test
    void itemCannotBeDispensedTwice() {
        Prescription p = prescription(medicine(50, today.plusDays(30)), 10);
        control.dispense(p);
        assertThrows(IllegalStateException.class, () -> control.dispense(p));
        assertTrue(control.findPending("P-1").isEmpty());
    }

    @Test
    void blankPatientIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> control.findPending(" "));
    }

    @Test
    void alertIsSentAtReorderLevel() {
        Medicine m = medicine(20, today.plusDays(30));
        PharmacistAlert alert = new PharmacistAlert();
        m.attach(alert);
        control.dispense(prescription(m, 10));
        assertEquals(1, alert.getMessages().size());
    }

    @Test
    void noAlertAboveReorderLevel() {
        Medicine m = medicine(21, today.plusDays(30));
        PharmacistAlert alert = new PharmacistAlert();
        m.attach(alert);
        control.dispense(prescription(m, 10));
        assertTrue(alert.getMessages().isEmpty());
    }

    @Test
    void integrationFindAndPartlyDispense() {
        Medicine available = medicine(50, today.plusDays(30));
        Medicine finished = medicine(0, today.plusDays(30));
        control.addPrescription(new Prescription("RX-2", "P-2", today, List.of(
                new PrescriptionItem(available, "1 daily", 5),
                new PrescriptionItem(finished, "1 weekly", 4))));
        Prescription p = control.findPending("P-2").get(0);
        control.dispense(p);
        assertEquals("Partly dispensed", p.getStatus());
        assertEquals(1, control.findPending("P-2").size());
    }
}
