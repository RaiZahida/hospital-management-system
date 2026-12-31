import java.io.IOException;
import java.nio.file.*;

// Test cases for UC-01: Register Patient
public class RegisterPatientTest {
    private static int failed = 0;

    private static void check(String testName, boolean passed) {
        System.out.println((passed ? "PASS: " : "FAIL: ") + testName);
        if (!passed) failed++;
    }

    public static void main(String[] args) throws IOException {
        Path file = Files.createTempFile("patients-test", ".csv");
        PatientRepository repository = new PatientRepository(file);

        // TC-01: a new patient is saved
        repository.save(new Patient(repository.nextId(), "Ali Khan", 25, "M",
                "03001234567", "Faisalabad"));
        check("TC-01 Register new patient",
                new PatientRepository(file).exists("Ali Khan", "03001234567"));

        // TC-02: the same name and phone is detected as a duplicate
        check("TC-02 Detect duplicate patient",
                repository.exists("ali khan", "03001234567"));

        Files.delete(file);
        if (failed > 0) System.exit(1);
    }
}
