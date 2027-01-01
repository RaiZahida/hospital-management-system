import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

// Small pieces of HTML that the patient page and the staff page share
final class Html {
    static final String HEAD = """
            <!doctype html><html lang="en"><head><meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <title>%s</title><link rel="icon" href="data:,">
            <link rel="stylesheet" href="/assets/style.css"></head>
            """;
    private static final String LOGO = "<svg viewBox='0 0 32 32' aria-hidden='true'><rect width='32' height='32' rx='9' fill='#1d4b8f'/><path d='M13 7h6v6h6v6h-6v6h-6v-6H7v-6h6z' fill='#fff'/></svg>";

    private Html() { }

    static String header(String links) {
        return "<header><div class='wrap'><a class='brand' href='/'>" + LOGO + " Hospital Management System</a><nav>"
                + links + "</nav></div></header>";
    }

    // The links for patients. After signing in, it also shows who they are.
    static String patientLinks(Patient patient) {
        String links = "<a href='/#doctors'>Doctors</a><a href='/my'>My appointments</a><a href='/staff'>Staff</a>";
        return patient == null ? links : links + "<form class='who' method='post' action='/signout'><span>"
                + safe(patient.getName()) + ", ID <b>" + patient.getId() + "</b></span><button>Sign out</button></form>";
    }

    static String bill(Bill bill, String totalLabel) {
        StringBuilder text = new StringBuilder("<dl class='bill'>");
        for (BillItem item : bill.getItems()) line(text, item.description(), rupees(item.amount()), "");
        if (bill.getDiscount().signum() > 0) line(text, "Senior discount (20%)", "-" + rupees(bill.getDiscount()), "");
        line(text, totalLabel, rupees(bill.getTotal()), " class='total'");
        return text + "</dl>";
    }

    private static void line(StringBuilder text, String name, String amount, String style) {
        text.append("<div").append(style).append("><dt>").append(safe(name)).append("</dt><dd>").append(amount).append("</dd></div>");
    }

    static String time(Visit visit) {
        return DateTimeFormatter.ofPattern("EEE d MMM yyyy, h:mm a", Locale.ENGLISH)
                .format(visit.getAppointment().getSlot().getStart());
    }

    static String rupees(BigDecimal amount) {
        return String.format("Rs %,.0f", amount);
    }

    // Stops text from being read as HTML
    static String safe(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("'", "&#39;").replace("\"", "&quot;");
    }
}
