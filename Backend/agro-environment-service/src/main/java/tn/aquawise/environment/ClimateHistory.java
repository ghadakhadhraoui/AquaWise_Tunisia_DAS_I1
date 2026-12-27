package tn.aquawise.environment;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

/** Past years of daily weather from the Open-Meteo archive, turned into low, typical and high months. */
@Component
class ClimateHistory {
    private final RestClient http;

    ClimateHistory(@Value("${ms2.climate.archive-url:https://archive-api.open-meteo.com}") String baseUrl) {
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(3000);
        requestFactory.setReadTimeout(12000); // Ten years of days is a large answer.
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(requestFactory).build();
    }

    Daily years(BigDecimal latitude, BigDecimal longitude, int fromYear, int toYear) {
        Reply reply;
        try {
            reply = http.get().uri("/v1/archive?latitude={lat}&longitude={lon}&start_date={from}&end_date={to}"
                            + "&daily=temperature_2m_mean,precipitation_sum,et0_fao_evapotranspiration&timezone=Africa/Tunis",
                    latitude.toPlainString(), longitude.toPlainString(), fromYear + "-01-01", toYear + "-12-31")
                    .retrieve().body(Reply.class);
        } catch (RestClientException error) {
            throw new WeatherUnavailableException("The Open-Meteo archive did not answer correctly", error);
        }
        if (reply == null || reply.daily() == null || reply.daily().time() == null) {
            throw new WeatherUnavailableException("The Open-Meteo archive returned no daily weather", null);
        }
        return reply.daily();
    }

    record Reply(Daily daily) { }

    record Daily(List<LocalDate> time,
                 @JsonProperty("temperature_2m_mean") List<BigDecimal> temperatureC,
                 @JsonProperty("precipitation_sum") List<BigDecimal> rainMm,
                 @JsonProperty("et0_fao_evapotranspiration") List<BigDecimal> et0Mm) { }

    record Range(BigDecimal low, BigDecimal typical, BigDecimal high) { }

    /** Total of each complete month. A month with one missing day is left out: a partial total would look dry. */
    static Map<YearMonth, BigDecimal> monthTotals(List<LocalDate> days, List<BigDecimal> values) {
        Map<YearMonth, BigDecimal> totals = new TreeMap<>();
        Map<YearMonth, Integer> known = new HashMap<>();
        for (int row = 0; row < days.size(); row++) {
            BigDecimal value = values == null || row >= values.size() ? null : values.get(row);
            if (value == null) continue;
            var month = YearMonth.from(days.get(row));
            totals.merge(month, value, BigDecimal::add);
            known.merge(month, 1, Integer::sum);
        }
        totals.keySet().removeIf(month -> known.get(month) != month.lengthOfMonth());
        return totals;
    }

    /** Second smallest, middle and second largest total. With fewer than four years: smallest, middle and largest. */
    static Range range(Collection<BigDecimal> yearTotals) {
        if (yearTotals.isEmpty()) return null;
        List<BigDecimal> sorted = yearTotals.stream().sorted().toList();
        int size = sorted.size();
        int edge = size < 4 ? 0 : 1;
        BigDecimal typical = sorted.get((size - 1) / 2).add(sorted.get(size / 2)).divide(BigDecimal.valueOf(2), 3, RoundingMode.HALF_UP);
        return new Range(sorted.get(edge), typical, sorted.get(size - 1 - edge));
    }
}
