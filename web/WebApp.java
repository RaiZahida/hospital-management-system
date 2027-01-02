import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.function.Predicate;

// The website: home page at http://localhost:8090, patients at /my, staff at /staff
public class WebApp {
    private static final int PORT = 8090;
    private final BookingControl booking = new BookingControl(Clock.systemDefaultZone());
    private final DispenseControl pharmacy = new DispenseControl(Clock.systemDefaultZone());
    private final BillingControl billing = new BillingControl();
    private final List<Doctor> doctors = new ArrayList<>();
    private final PatientDirectory patients = new PatientDirectory();
    private final VisitRecords visits = new VisitRecords(billing);
    private String message = "";

    public static void main(String[] args) throws IOException {
        WebApp app = new WebApp();
        app.addSampleData();
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", PORT), 0);
        for (String path : List.of("/staff", "/finish", "/pay")) server.createContext(path, app::handle);
        app.addChat(server);
        new PharmacyPage(app.pharmacy, app.visits, app).addTo(server);
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        System.out.println("Website:    http://localhost:" + PORT);
        System.out.println("Staff page: http://localhost:" + PORT + "/staff");
        System.out.println("Press Ctrl + C to stop.");
    }

    // The chat for patients, on the same website
    private void addChat(HttpServer server) {
        BillReply replies = new BillReply(patients.getPatients(), visits);
        ChatAssistant chat = new ChatAssistant(replies, booking, doctors, Clock.systemDefaultZone(), patients, visits);
        MyPage myPage = new MyPage(visits, this);
        myPage.addTo(server);
        new PatientChat(chat, patients, doctors, myPage, this).addTo(server);
    }

    // ---------- Sample data ----------

    private void addSampleData() {
        addDoctor("Dr. Ali Ahmed", "general", "fever, flu, stomach pain and general health");
        addDoctor("Dr. Maryam", "skin", "skin and hair problems");
        addDoctor("Dr. Ayesha Khan", "child", "babies and children");
        addDoctor("Dr. Sarfaraz", "bone", "back, knee and joint pain");
        // One patient in each step, so the staff page is easy to understand
        addVisit(new Patient("P001", "Ali Khan", 25, "M", "03001234567", "Faisalabad"), 25, 1, 10);
        Visit unpaid = addVisit(new Patient("P002", "Sakina Bibi", 67, "F", "03007654321", "Faisalabad"), 67, -1, 20);
        visits.finish(unpaid);
        Visit paid = addVisit(new Patient("P003", "Hamza Tariq", 34, "M", "03211234567", "Lahore"), 34, -2, 0);
        visits.finish(paid);
        visits.pay(paid);
    }

    // Each doctor works the next 7 days at these hours
    private void addDoctor(String name, String topic, String treats) {
        DoctorSchedule schedule = new DoctorSchedule("D" + (doctors.size() + 1));
        for (int day = 1; day <= 7; day++) {
            for (int hour : new int[] {10, 11, 12, 14, 15, 16}) {
                schedule.addSlot(new TimeSlot(LocalDate.now().plusDays(day).atTime(hour, 0)));
            }
        }
        doctors.add(new Doctor(name, topic, treats, schedule));
    }

    // An appointment with the general doctor at 10 AM, some days from now or before now
    private Visit addVisit(Patient patient, int age, int days, int tablets) {
        Doctor doctor = doctors.get(0);
        LocalDate date = LocalDate.now().plusDays(days);
        Appointment appointment = days > 0
                ? booking.book(patient.getId(), booking.getFreeSlots(doctor.schedule(), date).get(0))
                : new Appointment(patient.getId(), new TimeSlot(date.atTime(10, 0)), Clock.systemDefaultZone());
        BigDecimal charge = BigDecimal.ZERO;
        if (tablets > 0) {
            Medicine medicine = new Medicine("M001", "Paracetamol", new BigDecimal("5"), 100, 10,
                    LocalDate.now().plusYears(1));
            Prescription prescription = new Prescription("RX-" + patient.getId(), patient.getId(),
                    LocalDate.now(), List.of(new PrescriptionItem(medicine, "2 daily", tablets)));
            charge = pharmacy.dispense(prescription).charge();
        }
        patients.add(patient, age);
        return visits.add(patient, age, doctor.name(), appointment, charge);
    }

    // ---------- Requests ----------

    private synchronized void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        if (exchange.getRequestMethod().equals("POST")) {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            doAction(path, body.replace("row=", ""));
            exchange.getResponseHeaders().set("Location", "/staff");
            exchange.sendResponseHeaders(303, -1);
        } else if (path.equals("/staff")) {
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
            Visit visit = visits.getAll().get(Integer.parseInt(row));
            String name = visit.getPatient().getName();
            switch (path) {
                case "/finish" -> {
                    visits.finish(visit);
                    message = name + ": visit done. The bill is ready: " + Html.rupees(visit.getBill().getTotal()) + ".";
                }
                case "/pay" -> {
                    visits.pay(visit);
                    message = name + ": payment received.";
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
        String note = message.isEmpty() ? "" : "<p class='notice' role='status'>" + Html.safe(message) + "</p>";
        message = "";
        return Html.HEAD.formatted("Staff: appointments and bills") + "<body class='staff'>"
                + Html.header("<a href='/'>Patient website</a><a href='/pharmacy'>Pharmacy</a>") + "<main class='wrap'><h1>Appointments and bills</h1>"
                + "<p class='lead'>Each patient moves down this page: first the visit, then the payment.</p>" + note
                + section("1. Waiting for the doctor", "Click the button after the doctor has seen the patient. The bill is made at once.",
                        "Nobody is waiting.", visit -> !visit.isDone())
                + section("2. Waiting for payment", "The visit is done. Click the button when the patient pays.",
                        "No unpaid bills.", visit -> visit.isDone() && !visit.isPaid())
                + section("3. Paid", "Nothing more to do.", "No paid bills yet.", Visit::isPaid)
                + "</main></body></html>";
    }

    // One step of the flow, with the patients who are in it
    private String section(String title, String help, String empty, Predicate<Visit> isHere) {
        StringBuilder rows = new StringBuilder();
        int count = 0;
        for (int i = 0; i < visits.getAll().size(); i++) {
            Visit visit = visits.getAll().get(i);
            if (!isHere.test(visit)) continue;
            rows.append(row(i, visit));
            count++;
        }
        return "<section><h2>" + title + " <span class='badge'>" + count + "</span></h2><p>" + help + "</p>"
                + (count == 0 ? "<p class='empty'>" + empty + "</p>" : "<div class='box'><table><tr><th>Patient</th>"
                + "<th>Appointment</th><th>Bill</th><th><span hidden>Action</span></th></tr>" + rows + "</table></div>") + "</section>";
    }

    private String row(int i, Visit visit) {
        Patient patient = visit.getPatient();
        String action = "<span class='badge done'>Paid</span>";
        if (!visit.isDone()) action = button("/finish", i, "Visit done, make bill");
        else if (!visit.isPaid()) action = button("/pay", i, "Payment received");
        return "<tr><td><b>" + Html.safe(patient.getName()) + "</b><br><small>ID " + Html.safe(patient.getId()) + ", age "
                + visit.getAge() + "<br>" + Html.safe(patient.getPhone()) + "</small></td><td>" + Html.safe(visit.getDoctor())
                + "<br><small>" + Html.time(visit) + "</small></td><td>"
                + Html.bill(visits.billFor(visit), visit.isDone() ? "Total" : "Expected total") + "</td><td>" + action + "</td></tr>";
    }

    private String button(String path, int row, String label) {
        return "<form method='post' action='" + path + "'><input type='hidden' name='row' value='" + row
                + "'><button class='button'>" + label + "</button></form>";
    }
}
