import java.util.List;
import java.util.function.Supplier;

// One open chat. It starts without a patient, so anyone can ask a question.
public class ChatSession {
    // The free times we showed in this chat
    public record Offer(Doctor doctor, List<TimeSlot> slots) { }

    private String phone = "";
    private Offer offer;
    private Supplier<String> waiting;

    public String getPhone() { return phone; }
    public void signIn(String phone) { this.phone = phone; }

    public Offer getOffer() { return offer; }
    public void setOffer(Offer offer) { this.offer = offer; }

    // Keeps what the person asked for until they sign in
    public void waitForSignIn(Supplier<String> action) { this.waiting = action; }

    // Finishes what they asked for before signing in
    public String resume() {
        Supplier<String> action = waiting;
        waiting = null;
        return action == null ? "How can I help you?" : action.get();
    }
}
