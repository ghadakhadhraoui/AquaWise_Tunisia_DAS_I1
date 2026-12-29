package tn.aquawise.waterdemand.dto.response;

import tn.aquawise.waterdemand.dto.request.SeasonScenario;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Crop water for whole months, built from past years. A scenario, not a prediction. */
public record SeasonEstimateResponse(UUID plantingId, UUID plotId, UUID farmId, String cropCode, SeasonScenario scenario,
                                     String resultKind, String methodVersion, String climateSource, boolean demoData,
                                     List<Month> months, String note) {

    /** seasonDays: the days of the month when the crop is in the field. The month's ET0 is counted for those days only. */
    public record Month(String month, int seasonDays, BigDecimal et0Mm, BigDecimal meanKc, BigDecimal etcMm,
                        BigDecimal cropUseM3, BigDecimal grossM3) {}
}
