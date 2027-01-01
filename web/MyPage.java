import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// The "My appointments" page. It also remembers who is signed in, so patients enter their details only once.
public class MyPage {
    private final VisitRecords visits;
    private final Object lock;
    private final Map<String, Patient> signedIn = new ConcurrentHashMap<>();

    public MyPage(VisitRecords visits, Object lock) {
        this.visits = visits;
        this.lock = lock;
    }

    public void addTo(HttpServer server) {
        server.createContext("/my", this::show);
        server.createContext("/signout", this::signOut);
    }

    // ---------- Who is signed in ----------

    // The browser keeps only a random code, not the patient's details
    public void signIn(HttpExchange exchange, Patient patient) {
        String code = UUID.randomUUID().toString();
        signedIn.put(code, patient);
        exchange.getResponseHeaders().add("Set-Cookie", "patient=" + code + "; Path=/; HttpOnly; SameSite=Strict");
    }

    // Returns null if nobody is signed in
    public Patient getPatient(HttpExchange exchange) {
        return signedIn.get(readCode(exchange));
    }

    private String readCode(HttpExchange exchange) {
        for (String header : exchange.getRequestHeaders().getOrDefault("Cookie", List.of())) {
            for (String cookie : header.split(";\\s*")) {
                if (cookie.startsWith("patient=")) return cookie.substring("patient=".length());
            }
        }
        return "";
    }

    private void signOut(HttpExchange exchange) throws IOException {
        if (exchange.getRequestMethod().equals("POST")) {
            signedIn.remove(readCode(exchange));
            exchange.getResponseHeaders().add("Set-Cookie", "patient=; Path=/; Max-Age=0; HttpOnly; SameSite=Strict");
        }
        exchange.getResponseHeaders().set("Location", "/");
        exchange.sendResponseHeaders(303, -1);
        exchange.close();
    }

    // ---------- Page ----------

    private void show(HttpExchange exchange) throws IOException {
        Patient patient = getPatient(exchange);
        StringBuilder page = new StringBuilder(Html.HEAD.formatted("My appointments"));
        page.append("<body class='my'>").append(Html.header(Html.patientLinks(patient))).append("<main class='wrap' id='visits'>");
        if (patient == null) {
            page.append("<h1>My appointments</h1><p class='lead'>Sign in to see your appointments and bills. "
                    + "New here? Choose <b>I am new</b> and you will get a Patient ID.</p><div id='signin'></div>");
        } else {
            synchronized (lock) {
                addVisits(page, patient);
            }
        }
        page.append("</main>").append(Files.readString(Path.of("web/chat.html"))).append("</body></html>");
        byte[] bytes = page.toString().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private void addVisits(StringBuilder page, Patient patient) {
        List<Visit> own = visits.findByPatient(patient.getId());
        page.append("<div class='title'><h1>My appointments</h1><button class='button' data-say='Book an appointment'>"
                + "Book an appointment</button></div><p class='lead'>").append(Html.safe(patient.getName()))
                .append(", your Patient ID is <b class='id'>").append(patient.getId())
                .append("</b>. Use it with your phone number to sign in again.</p>");
        if (own.isEmpty()) page.append("<p class='empty'>You have no appointments yet. Book one and it will show here with its bill.</p>");
        for (int i = own.size() - 1; i >= 0; i--) page.append(card(own.get(i)));
    }

    private String card(Visit visit) {
        Bill bill = visits.billFor(visit);
        String next, title;
        if (visit.isPaid()) {
            next = "Everything is done. Thank you.";
            title = "Your bill";
        } else if (visit.isDone()) {
            next = "<b>Next:</b> pay " + Html.rupees(bill.getTotal()) + " at the reception.";
            title = "Your bill";
        } else {
            next = "<b>Next:</b> see the doctor at this time. You pay after the visit.";
            title = "Expected bill";
        }
        int done = visit.isPaid() ? 3 : visit.isDone() ? 2 : 1;
        StringBuilder steps = new StringBuilder("<ol class='track'>");
        String[] names = {"Booked", "Visit done", "Paid"};
        for (int i = 0; i < names.length; i++) {
            steps.append(i < done ? "<li class='on'" + (i == done - 1 ? " aria-current='step'>" : ">") : "<li>").append(names[i]).append("</li>");
        }
        return "<article class='visit'><div><h2>" + Html.safe(visit.getDoctor()) + "</h2><p class='when'>" + Html.time(visit)
                + "</p>" + steps + "</ol><p>" + next + "</p></div><div class='side'><h3>" + title + "</h3>"
                + Html.bill(bill, visit.isPaid() ? "Paid" : "Total") + "</div></article>";
    }
}
