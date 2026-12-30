public interface AppointmentState {
    default void reschedule(Appointment a, TimeSlot slot) {
        throw new IllegalStateException("Cannot reschedule this appointment");
    }

    default void cancel(Appointment a) {
        throw new IllegalStateException("Cannot cancel this appointment");
    }

    default void complete(Appointment a) {
        throw new IllegalStateException("Cannot complete this appointment");
    }

    default void markMissed(Appointment a) {
        throw new IllegalStateException("Cannot mark this appointment as missed");
    }
}
