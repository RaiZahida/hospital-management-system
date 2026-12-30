import static org.junit.jupiter.api.Assertions.*;

import java.time.*;
import org.junit.jupiter.api.Test;

class AppointmentTest {
    private final LocalDateTime now = LocalDateTime.of(2027, 1, 4, 8, 0);
    private final Clock clock = Clock.fixed(now.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    private final BookingControl control = new BookingControl(clock);

    private TimeSlot slot(int minutesAhead) {
        return new TimeSlot(now.plusMinutes(minutesAhead));
    }

    @Test
    void bookingFreeSlotSucceeds() {
        TimeSlot s = slot(180);
        Appointment a = control.book("P-1", s);
        assertFalse(s.isAvailable());
        assertInstanceOf(BookedState.class, a.getState());
    }

    @Test
    void bookingTakenSlotFails() {
        TimeSlot s = slot(180);
        control.book("P-1", s);
        assertThrows(IllegalStateException.class, () -> control.book("P-2", s));
    }

    @Test
    void blankPatientIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> control.book(" ", slot(180)));
    }

    @Test
    void missingSlotIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> control.book("P-1", null));
    }

    @Test
    void slotStartingNowIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> control.book("P-1", slot(0)));
    }

    @Test
    void cancelAtExactlyTwoHoursSucceeds() {
        TimeSlot s = slot(120);
        Appointment a = control.book("P-1", s);
        a.cancel();
        assertTrue(s.isAvailable());
        assertInstanceOf(CancelledState.class, a.getState());
    }

    @Test
    void cancelJustUnderTwoHoursFails() {
        Appointment a = control.book("P-1", slot(119));
        assertThrows(IllegalStateException.class, a::cancel);
    }

    @Test
    void rescheduleMovesToNewSlot() {
        TimeSlot first = slot(180);
        TimeSlot second = slot(240);
        Appointment a = control.book("P-1", first);
        a.reschedule(second);
        assertTrue(first.isAvailable());
        assertFalse(second.isAvailable());
        assertSame(second, a.getSlot());
    }

    @Test
    void rescheduleToTakenSlotKeepsOldSlot() {
        TimeSlot first = slot(180);
        TimeSlot second = slot(240);
        Appointment a = control.book("P-1", first);
        control.book("P-2", second);
        assertThrows(IllegalStateException.class, () -> a.reschedule(second));
        assertSame(first, a.getSlot());
        assertFalse(first.isAvailable());
    }

    @Test
    void completedAppointmentCannotBeCancelled() {
        Appointment a = control.book("P-1", slot(180));
        a.complete();
        assertThrows(IllegalStateException.class, a::cancel);
    }

    @Test
    void missedAppointmentCannotBeCompleted() {
        Appointment a = control.book("P-1", slot(180));
        a.markMissed();
        assertThrows(IllegalStateException.class, a::complete);
    }

    @Test
    void integrationFindBookAndCancel() {
        DoctorSchedule schedule = new DoctorSchedule("D-1");
        TimeSlot s = slot(180);
        schedule.addSlot(s);
        LocalDate date = now.toLocalDate();
        Appointment a = control.book("P-1", control.getFreeSlots(schedule, date).get(0));
        assertTrue(control.getFreeSlots(schedule, date).isEmpty());
        a.cancel();
        assertEquals(1, control.getFreeSlots(schedule, date).size());
    }
}
