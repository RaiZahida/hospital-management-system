import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PatientDirectoryTest {
    private final PatientDirectory directory = new PatientDirectory();

    @Test
    void newPatientGetsTheNextId() {
        directory.register("Ali Khan", "25", "03001234567");
        Patient second = directory.register("Sana Tariq", "60", "03111234567");
        assertEquals("P002", second.getId());
        assertEquals(60, directory.getAge(second));
    }

    @Test
    void samePhoneCannotRegisterTwice() {
        directory.register("Ali Khan", "25", "03001234567");
        assertThrows(IllegalArgumentException.class, () -> directory.register("Ahmed", "30", "03001234567"));
    }

    @Test
    void wrongDetailsAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> directory.register("Ali 1", "25", "03001234567"));
        assertThrows(IllegalArgumentException.class, () -> directory.register("Ali", "121", "03001234567"));
        assertThrows(IllegalArgumentException.class, () -> directory.register("Ali", "25", "0300123456"));
        assertTrue(directory.getPatients().isEmpty());
    }
}
