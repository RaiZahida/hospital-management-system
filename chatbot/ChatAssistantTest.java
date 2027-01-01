import static org.junit.jupiter.api.Assertions.*;

import java.time.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChatAssistantTest {
    private final ChatSession ali = signedIn("03001234567");
    private final ChatSession sakina = signedIn("03007654321");
    private final ChatSession guest = new ChatSession();

    private final Clock clock = Clock.fixed(Instant.parse("2027-01-04T08:00:00Z"), ZoneOffset.UTC);
    private final BookingControl booking = new BookingControl(clock);
    private final Doctor maryam = new Doctor("Dr. Maryam", "skin", "skin and hair problems", new DoctorSchedule("D2"));
    private final PatientDirectory patients = new PatientDirectory();
    private final VisitRecords visits = new VisitRecords(new BillingControl());
    private final ChatAssistant chat = new ChatAssistant(new BillReply(patients.getPatients(), visits), booking,
            List.of(maryam), clock, patients, visits);

    private static ChatSession signedIn(String phone) {
        ChatSession session = new ChatSession();
        session.signIn(phone);
        return session;
    }

    ChatAssistantTest() {
        patients.register("Ali Khan", "25", "03001234567");
        patients.register("Sakina Bibi", "67", "03007654321");
        for (int hour : new int[] {10, 11, 12}) {
            maryam.schedule().addSlot(new TimeSlot(LocalDateTime.of(2027, 1, 5, hour, 0)));
        }
    }

    @Test
    void patientBooksTheSecondTime() {
        assertTrue(chat.answer(ali, "skin").contains("2) 11:00 AM"));
        assertTrue(chat.answerBeforeAi(ali, "2").startsWith("Booked: Dr. Maryam, 5 Jan 2027, 11:00 AM"));
        assertEquals(1, booking.getAppointments().size());
    }

    @Test
    void dangerSignGivesEmergencyReplyAndNoBooking() {
        assertTrue(chat.answerBeforeAi(ali, "I have CHEST PAIN since morning").contains("1122"));
        assertTrue(booking.getAppointments().isEmpty());
    }

    @Test
    void normalProblemGoesToTheAi() {
        assertEquals("", chat.answerBeforeAi(ali, "I have a rash on my arm"));
    }

    @Test
    void guestSeesTimesButMustSignInToBook() {
        assertTrue(chat.answer(guest, "skin").contains("1) 10:00 AM"));
        assertTrue(chat.answerBeforeAi(guest, "1").startsWith(ChatAssistant.SIGN_IN));
        assertTrue(booking.getAppointments().isEmpty());

        guest.signIn("03001234567");
        assertTrue(guest.resume().startsWith("Booked: Dr. Maryam, 5 Jan 2027, 10:00 AM"));
        assertEquals("P001", booking.getAppointments().get(0).getPatientId());
    }

    @Test
    void guestCannotSeeABill() {
        String reply = chat.answer(guest, "bill");
        assertTrue(reply.startsWith(ChatAssistant.SIGN_IN));
        assertFalse(reply.contains("Rs"));
    }

    @Test
    void sameTimeCannotBeBookedByTwoPatients() {
        chat.answer(ali, "skin");
        chat.answer(sakina, "skin");
        chat.answerBeforeAi(ali, "1");
        assertTrue(chat.answerBeforeAi(sakina, "1").contains("just taken"));
        assertEquals(1, booking.getAppointments().size());
    }

    @Test
    void wrongNumberIsRefused() {
        chat.answer(ali, "skin");
        assertTrue(chat.answerBeforeAi(ali, "4").contains("from 1 to 3"));
        assertTrue(booking.getAppointments().isEmpty());
    }

    @Test
    void patientCanChooseByTime() {
        chat.answer(ali, "skin");
        assertTrue(chat.answerBeforeAi(ali, "the time is 12 pm").contains("12:00 PM"));
        assertEquals(1, booking.getAppointments().size());
    }

    @Test
    void timeInsideASentenceIsNotAChoice() {
        chat.answer(ali, "skin");
        assertEquals("", chat.answerBeforeAi(ali, "I have fever since 11 am"));
        assertTrue(booking.getAppointments().isEmpty());
    }

    @Test
    void patientCanAskForADoctor() {
        assertTrue(chat.answerBeforeAi(ali, "book with Dr. Maryam").contains("1) 10:00 AM"));
        assertTrue(chat.answerBeforeAi(ali, "How many doctors are there?").contains("Dr. Maryam: skin"));
    }

    @Test
    void doctorAndTimeTogetherBookAtOnce() {
        assertTrue(chat.answerBeforeAi(ali, "book with dr maryam at 12").startsWith("Booked: Dr. Maryam, 5 Jan 2027, 12:00 PM"));
    }

    @Test
    void bookingShowsThePatientIdAndTheExpectedBill() {
        String reply = chat.answerBeforeAi(sakina, "book with dr maryam at 10");
        assertTrue(reply.contains("Your Patient ID: P002"));
        assertTrue(reply.contains("Expected bill: Rs 1,200, with 20% senior discount"));
        assertEquals(1, visits.findByPatient("P002").size());
    }

    @Test
    void patientCanSeeTheirAppointmentsAndId() {
        chat.answerBeforeAi(ali, "book with dr maryam at 10");
        assertTrue(chat.answerBeforeAi(ali, "Show my appointments").contains("Status: Booked"));
        assertTrue(chat.answerBeforeAi(ali, "What is my ID?").contains("P001"));
        assertFalse(chat.answerBeforeAi(guest, "what is my id").contains("P001"));
    }

    @Test
    void friendlyReplyIsShownButNotAboutMedicineOrMoney() {
        assertEquals("I am fine, thank you!", chat.answer(ali, "other|I am fine, thank you!"));
        assertFalse(chat.answer(ali, "other|Take 500 mg Panadol").contains("Panadol"));
        assertFalse(chat.answer(ali, "other|Your bill is Rs 100").contains("Rs"));
    }
}
