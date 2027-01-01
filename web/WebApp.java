import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

// Small web page for the hospital: open http://localhost:8090
public class WebApp {
    private static final int PORT = 8090;

    // One row on the page: the patient, the appointment and the medicine charge
    private record Visit(Patient patient, int age, Appointment appointment, BigDecimal medicines) { }

    private final BookingControl booking = new BookingControl(Clock.systemDefaultZone());
    private final DispenseControl pharmacy = new DispenseControl(Clock.systemDefaultZone());
    private final BillingControl billing = new BillingControl();
    private final List<Visit> visits = new ArrayList<>();
    private final Map<Visit, Bill> bills = new HashMap<>();
    private String message = "";

    public static void main(String[] args) throws IOException {
        WebApp app = new WebApp();
        app.addSampleData();
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", PORT), 0);
        server.createContext("/", app::handle);
        server.start();
        System.out.println("Open http://localhost:" + PORT + "  (press Ctrl + C to stop)");
        app.startChatServer(System.getenv("CHAT_HOST"));
    }

    // ---------- Chatbot ----------

    // A second address that only Docker containers, such as n8n, can reach
    private void startChatServer(String host) throws IOException {
        if (host == null || host.isBlank()) {
            System.out.println("Chatbot address is off: n8n was not found.");
            return;
        }
        HttpServer server = HttpServer.create(new InetSocketAddress(host, PORT), 0);
        server.createContext("/api/bill", this::handleChat);
        server.start();
        System.out.println("n8n can use http://" + host + ":" + PORT + "/api/bill");
    }

    // n8n sends phone=..., and gets the reply as text
    private synchronized void handleChat(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestMethod().equals("POST")) {
            exchange.sendResponseHeaders(405, -1);
            exchange.close();
            return;
        }
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String phone = URLDecoder.decode(body.replace("phone=", ""), StandardCharsets.UTF_8);
        List<Patient> patients = visits.stream().map(Visit::patient).toList();
        byte[] reply = new BillReply(patients, billing).answer(phone).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(200, reply.length);
        exchange.getResponseBody().write(reply);
        exchange.close();
    }

    // ---------- Sample data ----------

    private void addSampleData() {
        addVisit(new Patient("P001", "Ali Khan", 25, "M", "03001234567", "Faisalabad"), 25, 10, 10);
        addVisit(new Patient("P002", "Sakina Bibi", 67, "F", "03007654321", "Faisalabad"), 67, 11, 20);
        addVisit(new Patient("P003", "Hamza Tariq", 34, "M", "03211234567", "Lahore"), 34, 12, 0);
    }

    // Books an appointment for tomorrow and gives the medicines through the pharmacy
    private void addVisit(Patient patient, int age, int hour, int tablets) {
        TimeSlot slot = new TimeSlot(LocalDate.now().plusDays(1).atTime(hour, 0));
        Appointment appointment = booking.book(patient.getId(), slot);
        BigDecimal charge = BigDecimal.ZERO;
        if (tablets > 0) {
            Medicine medicine = new Medicine("M001", "Paracetamol", new BigDecimal("5"), 100, 10,
                    LocalDate.now().plusYears(1));
            Prescription prescription = new Prescription("RX-" + patient.getId(), patient.getId(),
                    LocalDate.now(), List.of(new PrescriptionItem(medicine, "2 daily", tablets)));
            charge = pharmacy.dispense(prescription).charge();
        }
        visits.add(new Visit(patient, age, appointment, charge));
    }

    // ---------- Requests ----------

    private synchronized void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        if (exchange.getRequestMethod().equals("POST")) {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            doAction(path, body.replace("row=", ""));
            exchange.getResponseHeaders().set("Location", "/");
            exchange.sendResponseHeaders(303, -1);
        } else if (path.equals("/")) {
            byte[] html = page().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
            exchange.sendResponseHeaders(200, html.length);
            exchange.getResponseBody().write(html);
        } else {
            exchange.sendResponseHeaders(404, -1);
        }
        exchange.close();
    }

    // Runs when someone clicks a button
    private void doAction(String path, String row) {
        try {
            Visit visit = visits.get(Integer.parseInt(row));
            String name = visit.patient().getName();
            switch (path) {
                case "/complete" -> {
                    visit.appointment().complete();
                    message = name + ": appointment completed.";
                }
                case "/bill" -> {
                    bills.put(visit, billing.generate(visit.appointment(), visit.age(), visit.medicines()));
                    message = name + ": bill generated.";
                }
                case "/pay" -> {
                    bills.get(visit).markPaid();
                    message = name + ": bill paid.";
                }
                default -> message = "Unknown action.";
            }
        } catch (IllegalStateException e) {
            message = "Not allowed: " + e.getMessage();
        } catch (RuntimeException e) {
            message = "Something in the request was wrong.";
        }
    }

    // ---------- Page ----------

    private String page() {
        StringBuilder rows = new StringBuilder();
        for (int i = 0; i < visits.size(); i++) rows.append(row(i, visits.get(i)));
        String note = message.isEmpty() ? "" : "<p class='note'>" + safe(message) + "</p>";
        message = "";
        return """
                <!doctype html><html lang="en"><head><meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>Hospital Management System</title><style>
                body { font: 16px/1.5 system-ui, sans-serif; margin: 0; background: #f3f5f9; color: #1b2340; }
                header { background: #1f3f8f; color: #fff; padding: 18px 32px; font-size: 20px; font-weight: 600; }
                main { max-width: 1060px; margin: 28px auto; padding: 0 20px; }
                h1 { font-size: 24px; margin: 0 0 16px; }
                .box { overflow-x: auto; background: #fff; border: 1px solid #d8deea; border-radius: 8px; }
                table { width: 100%; border-collapse: collapse; }
                th, td { text-align: left; padding: 14px 16px; border-bottom: 1px solid #e6eaf2; vertical-align: top; }
                th { font-size: 14px; color: #55607a; } tr:last-child td { border-bottom: 0; }
                small { color: #55607a; } .total { font-weight: 700; }
                .note { background: #e4ecfd; border: 1px solid #b9ccf7; padding: 10px 16px; border-radius: 8px; }
                button { font: inherit; font-weight: 600; padding: 8px 14px; border: 0; border-radius: 6px;
                  background: #1f3f8f; color: #fff; cursor: pointer; } button:hover { background: #17306e; }
                .paid { color: #17693a; font-weight: 700; }
                </style></head><body><header>Hospital Management System</header><main>
                <h1>Appointments and bills</h1>""" + note + """
                <div class="box"><table><tr><th>Patient</th><th>Appointment</th><th>Status</th><th>Bill</th><th></th></tr>
                """ + rows + "</table></div></main></body></html>";
    }

    private String row(int i, Visit visit) {
        Patient patient = visit.patient();
        Bill bill = bills.get(visit);
        boolean completed = visit.appointment().getState() instanceof CompletedState;
        String time = visit.appointment().getSlot().getStart().format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a"));

        String action;
        if (!completed) action = button("/complete", i, "Complete");
        else if (bill == null) action = button("/bill", i, "Generate bill");
        else if (!bill.isPaid()) action = button("/pay", i, "Mark as paid");
        else action = "<span class='paid'>Paid</span>";

        return "<tr><td>" + safe(patient.getName()) + "<br><small>" + safe(patient.getId()) + ", age " + visit.age()
                + "</small></td><td>" + time + "</td><td>" + (completed ? "Completed" : "Booked")
                + "</td><td>" + billText(bill) + "</td><td>" + action + "</td></tr>";
    }

    private String billText(Bill bill) {
        if (bill == null) return "<small>No bill yet</small>";
        StringBuilder text = new StringBuilder();
        for (BillItem item : bill.getItems()) {
            text.append(safe(item.description())).append(": ").append(rupees(item.amount())).append("<br>");
        }
        if (bill.getDiscount().signum() > 0) {
            text.append("Senior discount: -").append(rupees(bill.getDiscount())).append("<br>");
        }
        return text + "<span class='total'>Total: " + rupees(bill.getTotal()) + "</span>";
    }

    private String button(String path, int row, String label) {
        return "<form method='post' action='" + path + "'><input type='hidden' name='row' value='" + row
                + "'><button>" + label + "</button></form>";
    }

    private String rupees(BigDecimal amount) {
        return String.format("Rs %,.2f", amount);
    }

    // Stops text from being read as HTML
    private String safe(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
