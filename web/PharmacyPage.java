import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// UC-03: the pharmacist's page, for dispensing medicine and checking stock
public class PharmacyPage {
    private final DispenseControl pharmacy;
    private final VisitRecords visits;
    private final Object lock;
    private final PharmacistAlert alert = new PharmacistAlert();
    private final List<Medicine> medicines = new ArrayList<>();
    private String message = "";

    public PharmacyPage(DispenseControl pharmacy, VisitRecords visits, Object lock) {
        this.pharmacy = pharmacy;
        this.visits = visits;
        this.lock = lock;
        addSampleData();
    }

    public void addTo(HttpServer server) {
        server.createContext("/pharmacy", this::handle);
    }

    // ---------- Sample data ----------

    private void addSampleData() {
        LocalDate nextYear = LocalDate.now().plusYears(1);
        Medicine amoxicillin = addMedicine("M002", "Amoxicillin 500 mg", "12", 20, 10, nextYear);
        Medicine vitamin = addMedicine("M003", "Vitamin D3", "40", 0, 5, nextYear);
        Medicine syrup = addMedicine("M004", "Cough syrup", "150", 30, 5, LocalDate.now().minusDays(1));
        pharmacy.addPrescription(new Prescription("RX-101", "P001", LocalDate.now(), List.of(
                new PrescriptionItem(amoxicillin, "3 daily", 15),
                new PrescriptionItem(vitamin, "1 weekly", 4),
                new PrescriptionItem(syrup, "2 daily", 1))));
    }

    private Medicine addMedicine(String id, String name, String price, int stock, int reorderLevel, LocalDate expiry) {
        Medicine medicine = new Medicine(id, name, new BigDecimal(price), stock, reorderLevel, expiry);
        medicine.attach(alert);
        medicines.add(medicine);
        return medicine;
    }

    // ---------- Requests ----------

    private void handle(HttpExchange exchange) throws IOException {
        if (exchange.getRequestMethod().equals("POST")) {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String patientId = value(body);
            synchronized (lock) {
                dispense(patientId);
            }
            exchange.getResponseHeaders().set("Location",
                    "/pharmacy?patient=" + URLEncoder.encode(patientId, StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(303, -1);
        } else {
            byte[] html;
            synchronized (lock) {
                html = page(value(exchange.getRequestURI().getRawQuery())).getBytes(StandardCharsets.UTF_8);
            }
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
            exchange.sendResponseHeaders(200, html.length);
            exchange.getResponseBody().write(html);
        }
        exchange.close();
    }

    // Reads the Patient ID from "patient=P001"
    private String value(String text) {
        if (text == null || !text.startsWith("patient=")) return "";
        try {
            return URLDecoder.decode(text.substring("patient=".length()), StandardCharsets.UTF_8).trim().toUpperCase(Locale.ROOT);
        } catch (IllegalArgumentException e) {
            return "";
        }
    }

    private void dispense(String patientId) {
        // The charge must go on a bill that is not made yet
        Visit visit = openVisit(patientId);
        if (visit == null) {
            message = "Not allowed: this patient has no visit waiting for a bill.";
            return;
        }
        try {
            List<Prescription> pending = pharmacy.findPending(patientId);
            if (pending.isEmpty()) {
                message = "No pending prescription for " + patientId + ".";
                return;
            }
            DispenseResult result = pharmacy.dispense(pending.get(0));
            visit.addMedicines(result.charge());
            message = result.given().size() + " medicine(s) given. " + Html.rupees(result.charge()) + " added to the bill."
                    + (result.notGiven().isEmpty() ? "" : " Not given: " + String.join(", ", result.notGiven()) + ".");
        } catch (IllegalStateException | IllegalArgumentException e) {
            message = "Not allowed: " + e.getMessage();
        }
    }

    private Visit openVisit(String patientId) {
        return visits.findByPatient(patientId).stream().filter(v -> !v.isDone()).findFirst().orElse(null);
    }

    // ---------- Page ----------

    private String page(String patientId) {
        String note = message.isEmpty() ? "" : "<p class='notice' role='status'>" + Html.safe(message) + "</p>";
        message = "";
        StringBuilder alerts = new StringBuilder();
        for (String text : alert.getMessages()) alerts.append("<p class='notice'>").append(Html.safe(text)).append("</p>");
        return Html.HEAD.formatted("Pharmacy") + "<body class='staff'>"
                + Html.header("<a href='/'>Patient website</a><a href='/staff'>Staff</a>") + "<main class='wrap'><h1>Pharmacy</h1>"
                + "<p class='lead'>Find the patient's prescription, then give the medicines.</p>" + note
                + "<section><h2>Dispense medicine</h2><p>Sample Patient ID: P001</p>"
                + "<form method='get' action='/pharmacy'><input name='patient' aria-label='Patient ID' placeholder='Patient ID' required value='"
                + Html.safe(patientId) + "'> <button class='button'>Find prescription</button></form>"
                + prescription(patientId) + "</section>" + "<section><h2>Medicine stock</h2><p>Low, finished and expired medicines are marked.</p>"
                + alerts + stock() + "</section></main></body></html>";
    }

    private String prescription(String patientId) {
        if (patientId.isEmpty()) return "";
        List<Prescription> pending = pharmacy.findPending(patientId);
        if (pending.isEmpty()) return "<p class='empty'>No pending prescription for " + Html.safe(patientId) + ".</p>";
        Prescription first = pending.get(0);
        StringBuilder rows = new StringBuilder();
        for (PrescriptionItem item : first.getPendingItems()) {
            Medicine medicine = item.getMedicine();
            rows.append("<tr><td><b>").append(Html.safe(medicine.getName())).append("</b></td><td>").append(Html.safe(item.getDose()))
                    .append("</td><td>").append(item.getQuantity()).append("</td><td>").append(status(medicine, item.getQuantity())).append("</td></tr>");
        }
        return "<p><b>" + Html.safe(first.getPrescriptionId()) + "</b> for " + Html.safe(patientId) + " (" + first.getStatus() + ")</p>"
                + "<div class='box'><table><tr><th>Medicine</th><th>Dose</th><th>Quantity</th><th>Status</th></tr>" + rows + "</table></div>"
                + "<form method='post' action='/pharmacy'><input type='hidden' name='patient' value='" + Html.safe(patientId)
                + "'><p><button class='button'>Dispense medicines</button></p></form>";
    }

    private String stock() {
        DateTimeFormatter date = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
        StringBuilder rows = new StringBuilder();
        for (Medicine medicine : medicines) {
            rows.append("<tr><td><b>").append(Html.safe(medicine.getName())).append("</b></td><td>").append(medicine.getStockQuantity())
                    .append("</td><td>").append(date.format(medicine.getExpiryDate())).append("</td><td>").append(status(medicine, 1)).append("</td></tr>");
        }
        return "<div class='box'><table><tr><th>Medicine</th><th>In stock</th><th>Expiry date</th><th>Status</th></tr>" + rows + "</table></div>";
    }

    private String status(Medicine medicine, int quantity) {
        if (medicine.isExpired(LocalDate.now())) return "<span class='badge'>Expired</span>";
        if (!medicine.canSupply(quantity)) return "<span class='badge'>Not in stock</span>";
        if (medicine.isLowStock()) return "<span class='badge'>Low stock</span>";
        return "<span class='badge done'>Available</span>";
    }
}
