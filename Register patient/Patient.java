// Stores the data of one patient
public class Patient {
    private final String id;
    private final String name;
    private final int age;
    private final String gender;
    private final String phone;
    private final String address;

    public Patient(String id, String name, int age, String gender, String phone, String address) {
        this.id = id;
        this.name = name;
        this.age = age;
        this.gender = gender;
        this.phone = phone;
        this.address = address;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getPhone() { return phone; }

    // One line for the file
    public String toCsv() {
        return id + "," + name + "," + age + "," + gender + "," + phone + "," + address;
    }

    @Override
    public String toString() {
        return "ID: " + id + "\nName: " + name + "\nAge: " + age + "\nGender: " + gender
                + "\nPhone: " + phone + "\nAddress: " + address;
    }
}
