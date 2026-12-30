import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class DoctorSchedule {
    private final String doctorId;
    private final List<TimeSlot> slots = new ArrayList<>();

    public DoctorSchedule(String doctorId) {
        this.doctorId = doctorId;
    }

    public String getDoctorId() {
        return doctorId;
    }

    public void addSlot(TimeSlot slot) {
        slots.add(slot);
    }

    public List<TimeSlot> findFree(LocalDate date) {
        return slots.stream()
                .filter(s -> s.isAvailable() && s.getStart().toLocalDate().equals(date))
                .toList();
    }
}
