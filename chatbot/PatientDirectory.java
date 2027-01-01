import java.util.*;

// The registered patients. New patients can register in the chat.
public class PatientDirectory {
    private final List<Patient> patients = new ArrayList<>();
    private final Map<String, Integer> ages = new HashMap<>();

    public void add(Patient patient, int age) {
        patients.add(patient);
        ages.put(patient.getId(), age);
    }

    // Uses the same rules as the Register Patient use case
    public Patient register(String name, String age, String phone) {
        if (!name.matches("[A-Za-z][A-Za-z .]{0,59}")) {
            throw new IllegalArgumentException("Please write your name with letters only.");
        }
        if (!age.matches("1[01][0-9]|120|[1-9]?[0-9]")) {
            throw new IllegalArgumentException("Please write an age from 0 to 120.");
        }
        if (!phone.matches("03[0-9]{9}")) {
            throw new IllegalArgumentException("Please write 11 digits starting with 03.");
        }
        if (patients.stream().anyMatch(p -> p.getPhone().equals(phone))) {
            throw new IllegalArgumentException("This phone number is already registered. Please use your Patient ID.");
        }
        String id = String.format("P%03d", patients.size() + 1);
        Patient patient = new Patient(id, name, Integer.parseInt(age), "-", phone, "-");
        add(patient, Integer.parseInt(age));
        return patient;
    }

    public List<Patient> getPatients() { return Collections.unmodifiableList(patients); }
    public int getAge(Patient patient) { return ages.get(patient.getId()); }
    public Patient findById(String id) {
        return patients.stream().filter(p -> p.getId().equalsIgnoreCase(id)).findFirst().orElse(null);
    }
}
