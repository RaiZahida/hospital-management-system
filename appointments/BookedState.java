public class BookedState implements AppointmentState {
    @Override
    public void reschedule(Appointment a, TimeSlot slot) {
        a.checkNotice();
        slot.markBooked();
        a.getSlot().release();
        a.setSlot(slot);
    }

    @Override
    public void cancel(Appointment a) {
        a.checkNotice();
        a.getSlot().release();
        a.setState(new CancelledState());
    }

    @Override
    public void complete(Appointment a) {
        a.setState(new CompletedState());
    }

    @Override
    public void markMissed(Appointment a) {
        a.setState(new MissedState());
    }
}
