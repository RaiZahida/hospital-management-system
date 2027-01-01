import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

// The home page, and the chat on its right side
public class PatientChat {
    private static final String AI_URL = System.getenv().getOrDefault("AI_URL",
            "http://localhost:5678/webhook/hospital-assistant");
    private static final String NOT_AVAILABLE = "Sorry, the assistant is not available right now. "
            + "Please contact the reception. In an emergency, call 1122.";

    private final ChatAssistant chat;
    private final PatientDirectory patients;
    private final List<Doctor> doctors;
    private final MyPage myPage;
    private final Object lock;
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    // One open chat, and its last few messages so the AI can follow the conversation
    private record Session(ChatSession chat, Deque<String> history) { }

    private final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(5)).build();

    public PatientChat(ChatAssistant chat, PatientDirectory patients, List<Doctor> doctors, MyPage myPage,
            Object lock) {
        this.chat = chat;
        this.patients = patients;
        this.doctors = doctors;
        this.myPage = myPage;
        this.lock = lock;
    }

    public void addTo(HttpServer server) {
        server.createContext("/", this::home);
        server.createContext("/assets/", this::asset);
        server.createContext("/chat/start", this::start);
        server.createContext("/chat/signin", this::signIn);
        server.createContext("/chat/register", this::register);
        server.createContext("/chat/message", this::message);
    }

    private void home(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestURI().getPath().equals("/")) {
            send(exchange, 404, "text/plain", "Page not found");
            return;
        }
        StringBuilder cards = new StringBuilder();
        synchronized (lock) {
            for (Doctor doctor : doctors) cards.append(card(doctor));
        }
        send(exchange, 200, "text/html", Files.readString(Path.of("web/home.html"))
                .replace("{{HEADER}}", Html.header(Html.patientLinks(myPage.getPatient(exchange))))
                .replace("{{DOCTORS}}", cards).replace("{{CHAT}}", Files.readString(Path.of("web/chat.html"))));
    }

    private String card(Doctor doctor) {
        String next = doctor.schedule().findFree(LocalDate.now().plusDays(1)).stream().findFirst()
                .map(slot -> "Tomorrow, " + slot.getStart().format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)))
                .orElse("Full tomorrow");
        return "<article class='doctor'><img src='/assets/doctor-" + doctor.topic() + ".svg' alt=''><div><h3>" + doctor.name()
                + "</h3><p>Treats " + doctor.treats() + "</p><small>Next free: " + next + "</small><button class='button' data-say='"
                + doctor.name() + "'>Book</button></div></article>";
    }

    // Pictures, fonts, style and script. Only simple file names are allowed.
    private void asset(HttpExchange exchange) throws IOException {
        String name = exchange.getRequestURI().getPath().substring("/assets/".length());
        Path file = Path.of("web/assets", name.matches("[a-z0-9-]+\\.[a-z0-9]+") ? name : "none");
        if (!Files.isRegularFile(file)) {
            send(exchange, 404, "text/plain", "File not found");
            return;
        }
        String type = switch (name.substring(name.indexOf('.') + 1)) {
            case "svg" -> "image/svg+xml";
            case "css" -> "text/css; charset=utf-8";
            case "js" -> "text/javascript; charset=utf-8";
            case "woff2" -> "font/woff2";
            case "jpg" -> "image/jpeg";
            case "png" -> "image/png";
            default -> "application/octet-stream";
        };
        byte[] bytes = Files.readAllBytes(file);
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    // Anyone can open the chat. They sign in only to book or to see a bill.
    private void start(HttpExchange exchange) throws IOException {
        String id = UUID.randomUUID().toString();
        ChatSession chatSession = new ChatSession();
        Patient patient = myPage.getPatient(exchange);
        String hello = "Hello! Tell me what is wrong, and I will find the right doctor for you.";
        if (patient != null) {
            chatSession.signIn(patient.getPhone());
            hello = "Hello " + patient.getName() + ", your Patient ID is " + patient.getId() + ". How can I help you?";
        }
        sessions.put(id, new Session(chatSession, new ArrayDeque<>()));
        send(exchange, 200, "text/plain", id + "\n" + hello);
    }

    // A patient proves who they are with the Patient ID and the registered phone number
    private void signIn(HttpExchange exchange) throws IOException {
        Map<String, String> form = readForm(exchange);
        synchronized (lock) {
            Patient patient = patients.findById(form.getOrDefault("id", "").trim());
            String phone = form.getOrDefault("phone", "").trim();
            if (patient == null || !patient.getPhone().equals(phone)) {
                send(exchange, 403, "text/plain", "The Patient ID and phone number do not match.");
            } else {
                finishSignIn(exchange, form, patient, "Thank you, " + patient.getName() + ".");
            }
        }
    }

    private void register(HttpExchange exchange) throws IOException {
        Map<String, String> form = readForm(exchange);
        synchronized (lock) {
            try {
                Patient patient = patients.register(form.getOrDefault("name", "").trim(),
                        form.getOrDefault("age", "").trim(), form.getOrDefault("phone", "").trim());
                finishSignIn(exchange, form, patient, "Welcome, " + patient.getName() + ". Your Patient ID is "
                        + patient.getId() + ". Please keep it.");
            } catch (IllegalArgumentException e) {
                send(exchange, 400, "text/plain", e.getMessage());
            }
        }
    }

    // Signs the chat in, and then does what the person asked for before
    private void finishSignIn(HttpExchange exchange, Map<String, String> form, Patient patient, String hello)
            throws IOException {
        myPage.signIn(exchange, patient);
        Session session = sessions.get(form.getOrDefault("session", ""));
        if (session == null) {  // signed in on the "My appointments" page, not in the chat
            send(exchange, 200, "text/plain", hello);
            return;
        }
        session.chat().signIn(patient.getPhone());
        String reply = session.chat().resume();
        remember(session, "Assistant: " + withoutDetails(reply));
        send(exchange, 200, "text/plain", hello + "\n" + reply);
    }

    private void message(HttpExchange exchange) throws IOException {
        Map<String, String> form = readForm(exchange);
        Session session = sessions.get(form.getOrDefault("session", ""));
        String text = form.getOrDefault("message", "").trim();
        if (session == null) {
            send(exchange, 403, "text/plain", "Please refresh the page and start again.");
        } else if (text.isEmpty() || text.length() > 500) {
            send(exchange, 400, "text/plain", "Please write a message of up to 500 letters.");
        } else {
            send(exchange, 200, "text/plain", reply(session, text));
        }
    }

    private synchronized void remember(Session session, String line) {
        session.history().addLast(line.replace("\n", " "));
        if (session.history().size() > 8) session.history().removeFirst();
    }

    private String reply(Session session, String text) {
        String ready;
        synchronized (lock) {
            ready = chat.answerBeforeAi(session.chat(), text);
        }
        if (ready.isEmpty()) {
            String aiText = askAi(text, String.join("\n", session.history()));
            if (aiText == null) return NOT_AVAILABLE;
            synchronized (lock) {
                ready = chat.answer(session.chat(), aiText);
            }
        }
        remember(session, "Patient: " + text);
        // The bill, the name and the Patient ID are never sent to the AI
        remember(session, "Assistant: " + withoutDetails(ready));
        return ready;
    }

    private String withoutDetails(String reply) {
        if (reply.startsWith("Hello ")) return "(showed the patient their own details)";
        if (reply.startsWith("Booked:")) return reply.split("\n")[0];
        return reply.replace(ChatAssistant.SIGN_IN, "");
    }

    // n8n and Gemini get only the conversation, never the name, phone or bill. Returns null if they do not answer.
    private String askAi(String text, String history) {
        String body = "message=" + URLEncoder.encode(text, StandardCharsets.UTF_8)
                + "&history=" + URLEncoder.encode(history, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder(URI.create(AI_URL)).timeout(Duration.ofSeconds(25))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) return response.body();
            System.out.println("n8n answered " + response.statusCode() + ". Is the workflow published?");
        } catch (IOException e) {
            System.out.println("n8n did not answer: " + e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return null;
    }

    // Turns "session=abc&message=hello" into a map
    private Map<String, String> readForm(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readNBytes(10_000), StandardCharsets.UTF_8);
        Map<String, String> form = new HashMap<>();
        for (String pair : body.split("&")) {
            String[] part = pair.split("=", 2);
            if (part.length == 2) form.put(part[0], URLDecoder.decode(part[1], StandardCharsets.UTF_8));
        }
        return form;
    }

    private void send(HttpExchange exchange, int status, String type, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
