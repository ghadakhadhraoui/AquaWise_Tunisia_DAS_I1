package tn.aquawise.journal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

// Builds analytics from records and local plan copies; it never calculates a plan.
@Service
// This operation reads data without making database changes.
@Transactional(readOnly = true)
public class AnalyticsService {
    private final IrrigationRecordService records;
    private final PlanDayCopyRepository plans;
    private final PlotAccessService access;
    private final org.springframework.beans.factory.ObjectProvider<WeatherClient> weather;
    private final BigDecimal thresholdPercent;
    private final BigDecimal thresholdM3;

    // Spring injects dependencies. @Value reads configurable limits, with defaults.
    public AnalyticsService(IrrigationRecordService records, PlanDayCopyRepository plans,
            PlotAccessService access, org.springframework.beans.factory.ObjectProvider<WeatherClient> weather,
            @Value("${journal.threshold-percent:30}") BigDecimal thresholdPercent,
            @Value("${journal.threshold-m3:5}") BigDecimal thresholdM3) {
        this.records = records;
        this.plans = plans;
        this.access = access;
        this.weather = weather;
        this.thresholdPercent = thresholdPercent;
        this.thresholdM3 = thresholdM3;
    }

    // Build the response in three steps: plan days, recorded volumes, comparisons.
    public AnalyticsResponse calculate(UUID plotId, LocalDate from, LocalDate to) {
        List<IrrigationRecord> recordList = records.findRecords(plotId, from, to);
        AnalyticsResponse result = new AnalyticsResponse();
        result.plotId = plotId;
        result.thresholds.percent = thresholdPercent;
        result.thresholds.minM3 = thresholdM3;
        // TreeMap keeps the dates in order. Only days with a plan or record are returned.
        Map<LocalDate, AnalyticsResponse.Day> days = new TreeMap<>();
        // Step 1: start with available plans, recording which planned quantity is used.
        for (PlanDayCopy plan : plans.findByPlotIdAndDateBetweenOrderByDateAsc(plotId, from, to)) {
            AnalyticsResponse.Day day = new AnalyticsResponse.Day();
            day.date = plan.getDate();
            day.plannedGrossM3 = plan.getGrossM3();
            day.plannedCropUseM3 = plan.getCropUseM3();
            if (plan.getGrossM3() != null) {
                day.planBasis = "GROSS_M3";
            } else if (plan.getCropUseM3() != null) {
                day.planBasis = "CROP_USE_M3";
            }
            days.put(day.date, day);
        }
        // Step 2: group records by date; add known volumes and count unknown volumes.
        for (IrrigationRecord record : recordList) {
            AnalyticsResponse.Day day = days.get(record.getDate());
            if (day == null) {
                day = new AnalyticsResponse.Day();
                day.date = record.getDate();
                days.put(day.date, day);
            }
            if (record.getVolumeM3() == null) {
                result.unknownRecordCount++;
                day.flag = "VOLUME_UNKNOWN";
            } else {
                result.totalRecordedM3 = result.totalRecordedM3.add(record.getVolumeM3());
                if (day.recordedM3 == null) {
                    day.recordedM3 = BigDecimal.ZERO;
                }
                day.recordedM3 = day.recordedM3.add(record.getVolumeM3());
            }
        }
        // Step 3: calculate each day's difference, keeping chronological order.
        for (AnalyticsResponse.Day day : days.values()) {
            compare(day);
            result.days.add(day);
        }
        addContext(result, recordList);
        return result;
    }

    // Step 4: for the flagged days, show the farmer's notes and the weather of MS2.
    private void addContext(AnalyticsResponse result, List<IrrigationRecord> recordList) {
        List<AnalyticsResponse.Day> flagged = result.days.stream().filter(day -> day.flag != null).toList();
        if (flagged.isEmpty()) return;
        for (AnalyticsResponse.Day day : flagged) {
            day.context = new AnalyticsResponse.Context();
            String notes = recordList.stream().filter(record -> record.getDate().equals(day.date) && record.getNote() != null
                    && !record.getNote().isBlank()).map(IrrigationRecord::getNote).collect(java.util.stream.Collectors.joining("; "));
            if (!notes.isEmpty()) day.context.farmerNote = notes;
        }
        // MS2 knows the last 90 days before today.
        LocalDate today = LocalDate.now(ZoneId.of("Africa/Tunis"));
        List<LocalDate> past = flagged.stream().map(day -> day.date).filter(date -> date.isBefore(today) && !date.isBefore(today.minusDays(90))).toList();
        WeatherClient client = weather.getIfAvailable();
        if (past.isEmpty() || client == null) return;
        try {
            FarmPlotClient.PlotAccess plot = access.check(result.plotId);
            if (plot == null || plot.latitude() == null || plot.longitude() == null) return;
            WeatherClient.Weather answer = client.daily(plot.latitude(), plot.longitude(),
                    past.get(0).toString(), past.get(past.size() - 1).toString(), PlotAccessService.bearer());
            for (AnalyticsResponse.Day day : flagged) for (WeatherClient.Day found : answer.days()) if (found.date().equals(day.date)) {
                day.context.weather = new AnalyticsResponse.Weather();
                day.context.weather.et0Mm = found.et0Mm();
                day.context.weather.rainMm = found.rainMm();
                day.context.weather.dataKind = found.dataKind();
                day.context.weather.provider = answer.provider();
                day.context.weather.demoData = answer.demoData();
            }
        } catch (RuntimeException error) {
            // The weather is optional: without MS2 the comparison is still complete.
            org.slf4j.LoggerFactory.getLogger(AnalyticsService.class).warn("Analytics without weather: {}", error.getMessage());
        }
    }

    // Handle missing data before arithmetic so unknown amounts never become zero.
    private void compare(AnalyticsResponse.Day day) {
        if ("VOLUME_UNKNOWN".equals(day.flag)) {
            // Even if another record has a volume, the day's full amount is unknown.
            day.recordedM3 = null;
            return;
        }
        BigDecimal planned = day.plannedGrossM3;
        if (planned == null && day.plannedCropUseM3 != null) {
            day.flag = "GROSS_VOLUME_UNKNOWN";
            return;
        }
        if (planned == null) {
            if (day.recordedM3 != null) {
                day.flag = "RECORD_WITHOUT_PLAN";
            }
            return;
        }
        // Only past plans can be marked as missing a record; use Tunisia's date.
        if (day.recordedM3 == null) {
            if (day.date.isBefore(LocalDate.now(ZoneId.of("Africa/Tunis")))) {
                day.flag = "PLAN_WITHOUT_RECORD";
            }
            return;
        }
        // Positive means more than planned; negative means less than planned.
        day.differenceM3 = day.recordedM3.subtract(planned);
        if (planned.signum() == 0) {
            return; // A percentage with zero as the divisor is undefined.
        }
        // Example: (60 - 38.33) / 38.33 * 100 is displayed as 57 percent.
        day.differencePercent = day.differenceM3.multiply(new BigDecimal("100"))
                .divide(planned, 0, RoundingMode.HALF_UP);
        // Compare before rounding: BOTH thresholds must be exceeded.
        BigDecimal percentLimit = planned.multiply(thresholdPercent).divide(new BigDecimal("100"));
        // abs() ignores the sign; compareTo(...) > 0 means strictly greater.
        if (day.differenceM3.abs().compareTo(thresholdM3) > 0
                && day.differenceM3.abs().compareTo(percentLimit) > 0) {
            day.flag = day.differenceM3.signum() > 0 ? "MORE_THAN_PLAN" : "LESS_THAN_PLAN";
        }
    }
}
