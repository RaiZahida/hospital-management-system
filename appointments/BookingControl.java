import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class BookingControl {
    private final Clock clock;
    private final List<Appointment> appointments = new ArrayList<>();

    public BookingControl(Clock clock) {
        this.clock = clock;
    }

    public List<TimeSlot> getFreeSlots(DoctorSchedule schedule, LocalDate date) {
        return schedule.findFree(date);
    }

    public Appointment book(String patientId, TimeSlot slot) {
        if (patientId == null || patientId.isBlank()) {
            throw new IllegalArgumentException("Patient ID is required");
        }
        if (slot == null) {
            throw new IllegalArgumentException("Slot is required");
        }
        if (!slot.getStart().isAfter(LocalDateTime.now(clock))) {
            throw new IllegalArgumentException("Slot is in the past");
        }
        slot.markBooked();
        Appointment appointment = new Appointment(patientId, slot, clock);
        appointments.add(appointment);
        return appointment;
    }

    public List<Appointment> getAppointments() {
        return List.copyOf(appointments);
    }
}
