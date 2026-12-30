import java.time.LocalDateTime;

public class TimeSlot {
    private final LocalDateTime start;
    private boolean available = true;

    public TimeSlot(LocalDateTime start) {
        this.start = start;
    }

    public LocalDateTime getStart() {
        return start;
    }

    public boolean isAvailable() {
        return available;
    }

    public void markBooked() {
        if (!available) {
            throw new IllegalStateException("Slot is already booked");
        }
        available = false;
    }

    public void release() {
        available = true;
    }
}
