package tn.aquawise.cropsuitability;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** The crop coefficient (Kc) of one day, with the four FAO-56 stages. Day 1 is the planting date. */
final class CropSeason {
    record Day(LocalDate date, int dayIndex, String stage, BigDecimal kc) { }

    private CropSeason() { }

    static boolean hasSeason(CropProfile crop) {
        return crop.stageIniDays != null && crop.stageDevDays != null && crop.stageMidDays != null
                && crop.stageLateDays != null && crop.kcIni != null && crop.kcMid != null && crop.kcEnd != null;
    }

    static int length(CropProfile crop) {
        return crop.stageIniDays + crop.stageDevDays + crop.stageMidDays + crop.stageLateDays;
    }

    static LocalDate lastDay(CropProfile crop, LocalDate plantedOn) { return plantedOn.plusDays(length(crop) - 1L); }

    /** Null before planting and after the last day. */
    static Day day(CropProfile crop, LocalDate plantedOn, LocalDate date) {
        long index = ChronoUnit.DAYS.between(plantedOn, date) + 1;
        if (index < 1 || index > length(crop)) return null;
        int day = (int) index;
        int endIni = crop.stageIniDays, endDev = endIni + crop.stageDevDays, endMid = endDev + crop.stageMidDays;
        if (day <= endIni) return new Day(date, day, "INITIAL", crop.kcIni);
        if (day <= endDev) return new Day(date, day, "DEVELOPMENT", line(crop.kcIni, crop.kcMid, day - endIni, crop.stageDevDays));
        if (day <= endMid) return new Day(date, day, "MID", crop.kcMid);
        return new Day(date, day, "LATE", line(crop.kcMid, crop.kcEnd, day - endMid, crop.stageLateDays));
    }

    private static BigDecimal line(BigDecimal before, BigDecimal after, int dayOfStage, int stageDays) {
        return after.subtract(before).multiply(BigDecimal.valueOf(dayOfStage))
                .divide(BigDecimal.valueOf(stageDays), 6, RoundingMode.HALF_UP).add(before).stripTrailingZeros();
    }
}
