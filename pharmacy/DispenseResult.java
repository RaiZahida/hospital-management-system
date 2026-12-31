import java.math.BigDecimal;
import java.util.List;

public record DispenseResult(List<PrescriptionItem> given, List<String> notGiven, BigDecimal charge) {
}
