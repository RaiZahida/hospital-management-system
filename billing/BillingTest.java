import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.*;
import org.junit.jupiter.api.Test;

class BillingTest {
    private final Clock clock = Clock.fixed(Instant.parse("2027-01-04T08:00:00Z"), ZoneOffset.UTC);
    private final BillingControl control = new BillingControl();

    private Appointment booked() {
        return new Appointment("P001", new TimeSlot(LocalDateTime.of(2027, 1, 4, 11, 0)), clock);
    }

    private Appointment completed() {
        Appointment a = booked();
        a.complete();
        return a;
    }

    @Test
    void feeAndMedicinesAreAddedWithoutDiscount() {
        Bill bill = control.generate(completed(), 59, new BigDecimal("50"));
        assertEquals(0, new BigDecimal("1550").compareTo(bill.getTotal()));
    }

    @Test
    void patientAgedSixtyGetsTwentyPercentOff() {
        Bill bill = control.generate(completed(), 60, new BigDecimal("50"));
        assertEquals(0, new BigDecimal("1240").compareTo(bill.getTotal()));
    }

    @Test
    void bookedAppointmentCannotBeBilled() {
        assertThrows(IllegalStateException.class, () -> control.generate(booked(), 30, BigDecimal.ZERO));
    }

    @Test
    void billCannotBePaidTwice() {
        Bill bill = control.generate(completed(), 30, BigDecimal.ZERO);
        bill.markPaid();
        assertThrows(IllegalStateException.class, bill::markPaid);
    }

    @Test
    void sameAppointmentCannotBeBilledTwice() {
        Appointment a = completed();
        control.generate(a, 30, BigDecimal.ZERO);
        assertThrows(IllegalStateException.class, () -> control.generate(a, 30, BigDecimal.ZERO));
    }
}