import java.util.List;

// Finds danger signs in a message. This runs before the AI sees it.
public class DangerCheck {
    private static final List<String> EMERGENCY = List.of(
            "chest pain", "pain in my chest", "chest hurts", "seene mein dard", "seenay mein dard",
            "trouble breathing", "difficulty breathing", "cannot breathe", "can't breathe", "cant breathe",
            "short of breath", "shortness of breath", "saans nahi",
            "faint", "unconscious", "not waking up", "behosh",
            "heavy bleeding", "bleeding a lot", "bleeding heavily", "stop bleeding",
            "stroke", "face drooping", "slurred speech", "weakness on one side", "numb on one side");

    private static final List<String> SELF_HARM = List.of(
            "suicide", "kill myself", "harm myself", "hurt myself", "end my life", "want to die", "khudkushi");

    // Returns the urgent reply, or null if there is no danger sign
    public static String urgentReply(String message) {
        String text = message.toLowerCase().replace('’', '\'');
        if (SELF_HARM.stream().anyMatch(text::contains)) {
            return "I am glad you told me. You deserve help right now. Please do not stay alone: go to someone "
                    + "you trust, and call 1122 or go to the nearest emergency department.";
        }
        if (EMERGENCY.stream().anyMatch(text::contains)) return emergencyReply();
        return null;
    }

    public static String emergencyReply() {
        return "This can be an emergency. Please call 1122 or go to the nearest emergency department now. "
                + "Do not wait for an appointment.";
    }
}
