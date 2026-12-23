package tn.aquawise.journal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// A response, not a database table. Public fields keep this small data container simple.
public class AnalyticsResponse {
    public UUID plotId;
    // Only known volumes are added; check unknownRecordCount for incomplete input.
    public BigDecimal totalRecordedM3 = BigDecimal.ZERO;
    public int unknownRecordCount;
    public Thresholds thresholds = new Thresholds();
    // A list becomes a JSON array. These calculated days are not database entities.
    public List<Day> days = new ArrayList<>();
    public String note = "Total includes known volumes only. A flag shows a large difference, "
            + "not its cause. Missing records do not prove zero water use.";

    // Small nested containers keep the response shape together in one file.
    public static class Thresholds {
        public BigDecimal percent;
        public BigDecimal minM3;
    }

    // One day's result. Null amounts/differences mean the data is insufficient.
    public static class Day {
        public LocalDate date;
        public BigDecimal plannedGrossM3;
        public BigDecimal plannedCropUseM3;
        public String planBasis;
        public BigDecimal recordedM3;
        public BigDecimal differenceM3;
        public BigDecimal differencePercent;
        public String flag;
        // Comparing amounts cannot tell us why irrigation differed from a plan.
        public String cause = "UNKNOWN";
    }
}
