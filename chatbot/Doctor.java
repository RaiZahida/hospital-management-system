// A doctor: the topic is the word Gemini uses (general, skin, child or bone), and treats is shown to patients
public record Doctor(String name, String topic, String treats, DoctorSchedule schedule) {
}
