import java.io.IOException;
import java.util.Scanner;

// UC-01: Register Patient
public class RegisterPatient {
    private static final Scanner input = new Scanner(System.in);

    // Keeps asking until the input matches the rule
    private static String ask(String question, String rule, String error) {
        while (true) {
            System.out.print(question);
            String value = input.nextLine().trim();
            if (value.matches(rule)) return value;
            System.out.println(error);
        }
    }

    public static void main(String[] args) throws IOException {
        PatientRepository repository = new PatientRepository();
        System.out.println("=== Register Patient ===");

        String name = ask("Name: ", "[A-Za-z][A-Za-z .]*", "Use letters only.");
        int age = Integer.parseInt(ask("Age: ", "1[01][0-9]|120|[1-9]?[0-9]", "Enter age from 0 to 120."));
        String gender = ask("Gender (M/F/O): ", "[MFOmfo]", "Enter M, F or O.").toUpperCase();
        String phone = ask("Phone (03XXXXXXXXX): ", "03[0-9]{9}", "Enter 11 digits starting with 03.");
        String address = ask("Address: ", ".+", "Address cannot be empty.");

        if (repository.exists(name, phone)) {
            System.out.println("This patient is already registered.");
            return;
        }

        Patient patient = new Patient(repository.nextId(), name, age, gender, phone, address);
        repository.save(patient);
        System.out.println("\nPatient registered successfully!\n" + patient);
    }
}
