import java.time.Clock;
import java.time.LocalDateTime;

public class Appointment {
    private final String patientId;
    private final Clock clock;
    private TimeSlot slot;
    private AppointmentState state = new BookedState();

    public Appointment(String patientId, TimeSlot slot, Clock clock) {
        this.patientId = patientId;
        this.slot = slot;
        this.clock = clock;
    }

    public void reschedule(TimeSlot newSlot) {
        state.reschedule(this, newSlot);
    }

    public void cancel() {
        state.cancel(this);
    }

    public void complete() {
        state.complete(this);
    }

    public void markMissed() {
        state.markMissed(this);
    }

    void checkNotice() {
        if (LocalDateTime.now(clock).plusHours(2).isAfter(slot.getStart())) {
            throw new IllegalStateException("Changes need at least 2 hours notice");
        }
    }

    void setState(AppointmentState state) {
        this.state = state;
    }

    void setSlot(TimeSlot slot) {
        this.slot = slot;
    }

    public AppointmentState getState() {
        return state;
    }

    public TimeSlot getSlot() {
        return slot;
    }

    public String getPatientId() {
        return patientId;
    }
}
