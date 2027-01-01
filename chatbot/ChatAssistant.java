import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The chatbot: books appointments, and shows patients their own appointments and bills
public class ChatAssistant {
    private static final int MAX_CHOICES = 3;
    private static final int DAYS_AHEAD = 7;
    // Only a time and small words around it, so "fever since 4 pm" is not taken as a choice
    private static final Pattern TIME_ONLY = Pattern.compile(
            "(?:(?:the|time|is|at|ok|okay|yes|please|book|for|i|want)\\s+)*(1[0-2]|[1-9])(?::00)?\\s*(?:am|pm|baje)(?:\\s+please)?");
    // A time inside a booking request, such as "at 12" or "4 pm"
    private static final Pattern TIME_IN_TEXT = Pattern.compile("\\bat (1[0-2]|[1-9])\\b|\\b(1[0-2]|[1-9])(?::00)?\\s*(?:am|pm|baje)\\b");
    // The AI may chat, but it may not talk about doses or money, or say that something is booked
    private static final Pattern NOT_ALLOWED = Pattern.compile(
            "(?i)\\b\\d+\\s*(mg|ml|tablets?)\\b|\\brs\\b|rupees|paracetamol|panadol|ibuprofen|aspirin|antibiotic|\\bbooked\\b");
    private static final Pattern MY_ID = Pattern.compile("\\bmy (patient )?id\\b");
    private static final Pattern MY_VISITS = Pattern.compile("\\b(my|show|see) (my )?(appointments?|bookings?|bills?)\\b");
    private static final Pattern WANTS_CHANGE = Pattern.compile("\\b(book|make|get|want|need|cancel|change|move|reschedule)\\b");
    private static final String HELP = "I can book an appointment or tell you about your bill. "
            + "What problem do you have?";

    // The website shows a small sign in form when a reply starts with this
    public static final String SIGN_IN = "[sign-in]";

    private final BillReply billReply;
    private final BookingControl booking;
    private final List<Doctor> doctors;
    private final Clock clock;
    private final PatientDirectory patients;
    private final VisitRecords visits;

    public ChatAssistant(BillReply billReply, BookingControl booking, List<Doctor> doctors, Clock clock,
            PatientDirectory patients, VisitRecords visits) {
        this.billReply = billReply;
        this.booking = booking;
        this.doctors = doctors;
        this.clock = clock;
        this.patients = patients;
        this.visits = visits;
    }

    // Step 1, before the AI: danger signs, choices like "2" or "4 pm", and questions about doctors.
    // Returns "" if the AI is needed.
    public String answerBeforeAi(ChatSession session, String message) {
        String urgent = DangerCheck.urgentReply(message);
        if (urgent != null) return urgent;
        String text = message.trim().toLowerCase().replaceAll("[.!?]+$", "");

        String choice = text.replaceAll("^(option|number)\\s*", "");
        if (choice.matches("[0-9]")) return choose(session, Integer.parseInt(choice));
        Matcher time = TIME_ONLY.matcher(text);
        if (time.matches()) return choose(session, findByHour(session, Integer.parseInt(time.group(1))));

        if (MY_ID.matcher(text).find()) {
            return withPatient(session, "A Patient ID looks like P002. If you forgot yours, please ask the reception. "
                    + "If you are new, register here.",
                    patient -> "Hello " + patient.getName() + ", your Patient ID is " + patient.getId() + ".");
        }
        if (MY_VISITS.matcher(text).find() && !WANTS_CHANGE.matcher(text).find()) return showVisits(session);

        for (Doctor doctor : doctors) {
            if (isAskingFor(doctor, text)) return bookOrOffer(session, doctor, text);
        }
        return text.matches(".*\\bdoctors\\b.*|.*(kitne|kaun se|kon se) doctor.*|.*\\b(book|make|get|want|need)( me)? (an |my )?appointment")
                ? listDoctors() : "";
    }

    // Step 2, after the AI: it gives us a topic such as "skin", or "other|a short friendly reply"
    public String answer(ChatSession session, String aiText) {
        String[] parts = aiText.trim().split("\\|", 2);
        String word = parts[0].trim().toLowerCase();
        if (word.equals("emergency")) return DangerCheck.emergencyReply();
        if (word.equals("bill")) return showVisits(session);
        for (Doctor doctor : doctors) {
            if (doctor.topic().equals(word)) return offerTimes(session, doctor);
        }
        String friendly = parts.length == 2 ? parts[1].trim() : "";
        boolean usable = word.equals("other") && !friendly.isEmpty() && friendly.length() <= 400
                && !NOT_ALLOWED.matcher(friendly).find();
        return usable ? friendly : HELP;
    }

    private String showVisits(ChatSession session) {
        return withPatient(session, "To show your appointments and bills, I need to know who you are.",
                patient -> billReply.answer(patient.getPhone()));
    }

    // Does the action now, or after the person signs in
    private String withPatient(ChatSession session, String reason, Function<Patient, String> action) {
        Patient patient = billReply.findPatient(session.getPhone());
        if (patient != null) return action.apply(patient);
        session.waitForSignIn(() -> withPatient(session, reason, action));
        return SIGN_IN + reason;
    }

    // "book with dr maryam at 12" books at once if that time is free. Otherwise it shows the free times.
    private String bookOrOffer(ChatSession session, Doctor doctor, String text) {
        String offer = offerTimes(session, doctor);
        Matcher time = TIME_IN_TEXT.matcher(text);
        if (!time.find()) return offer;
        int hour = Integer.parseInt(time.group(1) != null ? time.group(1) : time.group(2));
        for (TimeSlot slot : booking.getFreeSlots(doctor.schedule(), LocalDate.now(clock).plusDays(1))) {
            if (slot.getStart().getHour() % 12 == hour % 12) return book(session, doctor, slot);
        }
        return "That time is not free tomorrow. " + offer;
    }

    private String offerTimes(ChatSession session, Doctor doctor) {
        Patient patient = billReply.findPatient(session.getPhone());
        for (int day = 1; day <= DAYS_AHEAD; day++) {
            LocalDate date = LocalDate.now(clock).plusDays(day);
            List<TimeSlot> slots = booking.getFreeSlots(doctor.schedule(), date).stream()
                    .filter(slot -> !isBusy(patient, slot)).limit(MAX_CHOICES).toList();
            if (slots.isEmpty()) continue;
            session.setOffer(new ChatSession.Offer(doctor, slots));
            StringBuilder reply = new StringBuilder(doctor.name() + " treats " + doctor.treats() + ". Free times on "
                    + format(date, "d MMM") + ":");
            for (int i = 0; i < slots.size(); i++) {
                reply.append("\n").append(i + 1).append(") ").append(format(slots.get(i).getStart(), "h:mm a"));
            }
            return reply + "\nWhich time do you want?";
        }
        return doctor.name() + " has no free time this week. Please contact the reception.";
    }

    // The person chose a number from the times we showed
    private String choose(ChatSession session, int number) {
        ChatSession.Offer offer = session.getOffer();
        if (offer == null) return "Please tell me your problem first, for example: I have a rash.";
        if (number < 1 || number > offer.slots().size()) {
            return "Please choose one of the times I showed you. Send a number from 1 to " + offer.slots().size() + ".";
        }
        return book(session, offer.doctor(), offer.slots().get(number - 1));
    }

    private String book(ChatSession session, Doctor doctor, TimeSlot slot) {
        String when = format(slot.getStart(), "d MMM, h:mm a");
        return withPatient(session, "Good choice: " + doctor.name() + ", " + when + ". Who is the appointment for?", patient -> {
            if (!slot.isAvailable()) return "Sorry, that time was just taken. " + offerTimes(session, doctor);
            if (isBusy(patient, slot)) return "You already have an appointment at that time. " + offerTimes(session, doctor);
            Appointment appointment = booking.book(patient.getId(), slot);
            session.setOffer(null);
            Visit visit = visits.add(patient, patients.getAge(patient), doctor.name(), appointment, BigDecimal.ZERO);
            Bill expected = visits.billFor(visit);
            return "Booked: " + doctor.name() + ", " + format(slot.getStart(), "d MMM yyyy, h:mm a")
                    + ".\nYour Patient ID: " + patient.getId()
                    + String.format("\nExpected bill: Rs %,.0f", expected.getTotal())
                    + (expected.getDiscount().signum() > 0 ? ", with 20% senior discount" : "")
                    + ". You pay after the visit.\nIf you feel worse before then, call 1122.";
        });
    }

    // The number of the offered time that starts at this hour, or 0 if there is none
    private int findByHour(ChatSession session, int hour) {
        if (session.getOffer() == null) return 0;
        List<TimeSlot> slots = session.getOffer().slots();
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i).getStart().getHour() % 12 == hour % 12) return i + 1;
        }
        return 0;
    }

    // True for "doctor ali" or "dr maryam"
    private boolean isAskingFor(Doctor doctor, String text) {
        for (String name : doctor.name().toLowerCase().replace("dr. ", "").split(" ")) {
            if (text.matches(".*\\b(dr|doctor)\\.?\\s+" + name + "\\b.*")) return true;
        }
        return false;
    }

    private String listDoctors() {
        StringBuilder reply = new StringBuilder("We have " + doctors.size() + " doctors. Choose one, or tell me your problem:");
        for (Doctor doctor : doctors) {
            reply.append("\n- ").append(doctor.name()).append(": ").append(doctor.treats());
        }
        return reply.toString();
    }

    // True if the patient already has an appointment at this time
    private boolean isBusy(Patient patient, TimeSlot slot) {
        return patient != null && booking.getAppointments().stream().anyMatch(a -> a.getPatientId().equals(patient.getId())
                && a.getState() instanceof BookedState && a.getSlot().getStart().equals(slot.getStart()));
    }

    private String format(java.time.temporal.TemporalAccessor time, String pattern) {
        return DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH).format(time);
    }
}
