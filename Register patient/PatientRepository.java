import java.io.IOException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;

// Saves and reads patients from patients.csv
public class PatientRepository {
    private final Path file;
    private final List<Patient> patients = new ArrayList<>();

    public PatientRepository() throws IOException {
        this(Path.of("patients.csv"));
    }

    // Tests use this to work with a separate file
    public PatientRepository(Path file) throws IOException {
        this.file = file;
        if (!Files.exists(file)) return;
        for (String line : Files.readAllLines(file)) {
            String[] p = line.split(",", 6);
            if (p.length == 6) {
                patients.add(new Patient(p[0], p[1], Integer.parseInt(p[2]), p[3], p[4], p[5]));
            }
        }
    }

    public boolean exists(String name, String phone) {
        for (Patient p : patients) {
            if (p.getName().equalsIgnoreCase(name) && p.getPhone().equals(phone)) return true;
        }
        return false;
    }

    public String nextId() {
        return String.format("P%03d", patients.size() + 1);
    }

    public void save(Patient patient) throws IOException {
        Files.writeString(file, patient.toCsv() + System.lineSeparator(),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        patients.add(patient);
    }
}
