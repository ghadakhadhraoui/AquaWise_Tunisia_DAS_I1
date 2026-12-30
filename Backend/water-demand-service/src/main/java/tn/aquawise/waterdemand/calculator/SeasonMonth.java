package tn.aquawise.waterdemand.calculator;

import java.math.BigDecimal;
import java.time.YearMonth;
import tn.aquawise.waterdemand.dto.request.SeasonScenario;

/**
 * One calculated month of one scenario.
 * pastMonthEt0Mm is the total of the whole month (from MS2); et0Mm is the part for the seasonDays with a crop.
 */
public record SeasonMonth(SeasonScenario scenario, YearMonth month, int seasonDays, BigDecimal pastMonthEt0Mm,
                          BigDecimal et0Mm, BigDecimal meanKc, BigDecimal etcMm, BigDecimal cropUseM3,
                          BigDecimal grossM3) {}
