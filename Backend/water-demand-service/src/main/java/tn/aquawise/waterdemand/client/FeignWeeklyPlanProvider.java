package tn.aquawise.waterdemand.client;

import feign.FeignException;
import feign.codec.DecodeException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import tn.aquawise.waterdemand.client.ms1.FarmPlotClient;
import tn.aquawise.waterdemand.client.ms2.WeatherClient;
import tn.aquawise.waterdemand.client.ms3.CropSuitabilityClient;
import tn.aquawise.waterdemand.exception.ProviderException;
import tn.aquawise.waterdemand.service.WeeklyPlanProvider;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Gets the weekly plan data from MS3, MS1 and MS2 with OpenFeign, forwarding the user's token.
 * It checks every answer: a wrong identifier, a duplicate date or a non-forecast day is refused.
 */
@Component
public class FeignWeeklyPlanProvider implements WeeklyPlanProvider {
    private final CropSuitabilityClient crops;
    private final FarmPlotClient farms;
    private final WeatherClient weather;

    public FeignWeeklyPlanProvider(CropSuitabilityClient crops, FarmPlotClient farms, WeatherClient weather) {
        this.crops = crops;
        this.farms = farms;
        this.weather = weather;
    }

    @Override
    public Planting planting(UUID plantingId, LocalDate from, LocalDate to, String ownerSub) {
        String token = bearer(ownerSub);
        var reply = call(() -> crops.getDailyKc(plantingId, from.toString(), to.toString(), token));
        if (reply == null) {
            throw invalid("planting");
        }
        requireId(plantingId, reply.plantingId(), "plantingId");
        UUID plotId = uuid(reply.plotId(), "plotId");
        UUID farmId = uuid(reply.farmId(), "farmId");
        requireText(reply.source(), "source");
        Map<LocalDate, BigDecimal> kc = new HashMap<>();
        for (var day : orEmpty(reply.days())) {
            if (day == null) {
                throw invalid("days");
            }
            requireDate(day.date(), from, to, kc);
            requireText(day.stage(), "stage " + day.date());
            kc.put(day.date(), day.kc());
        }
        return new Planting(plotId, farmId, reply.cropCode(), reply.profileVersion() == null ? 0 : reply.profileVersion(),
                kc, Boolean.TRUE.equals(reply.demoData()));
    }

    @Override
    public Plot plot(UUID plotId, UUID farmId, String ownerSub) {
        String token = bearer(ownerSub);
        var reply = call(() -> farms.getPlot(plotId, token));
        if (reply == null) {
            throw invalid("plot");
        }
        requireId(plotId, reply.id(), "plotId");
        requireId(farmId, reply.farmId(), "farmId");
        String expectedKind = reply.efficiencyFraction() == null ? "UNKNOWN" : "DECLARED";
        if (!expectedKind.equals(reply.efficiencyKind())) {
            throw invalid("efficiencyKind");
        }
        return new Plot(reply.areaM2(), reply.efficiencyFraction(), new Location(reply.latitude(), reply.longitude()),
                Boolean.TRUE.equals(reply.demoData()));
    }

    @Override
    public Weather weather(Location location, LocalDate from, LocalDate to, String ownerSub) {
        String token = bearer(ownerSub);
        var reply = call(() -> weather.getDailyWeather(location.latitude(), location.longitude(),
                from.toString(), to.toString(), token));
        if (reply == null) {
            throw invalid("weather");
        }
        requireCoordinate(reply.latitude(), location.latitude(), "latitude");
        requireCoordinate(reply.longitude(), location.longitude(), "longitude");
        if (reply.demoData() == null) {
            throw invalid("demoData");
        }
        Map<LocalDate, WeatherDay> days = new HashMap<>();
        for (var day : orEmpty(reply.days())) {
            if (day == null) {
                throw invalid("days");
            }
            requireDate(day.date(), from, to, days);
            if (!"FORECAST".equals(day.dataKind())) {
                throw invalid("dataKind " + day.date());
            }
            days.put(day.date(), new WeatherDay(day.et0Mm(), day.rainMm()));
        }
        return new Weather(reply.provider(), reply.fetchedAt(), reply.stale(), days, reply.demoData());
    }

    /** The token of the current request, only if it belongs to the plan owner. */
    private static String bearer(String ownerSub) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwt) || !jwt.isAuthenticated()
                || !ownerSub.equals(jwt.getToken().getSubject())) {
            throw new ProviderException(ProviderException.Kind.UNAUTHORIZED);
        }
        return "Bearer " + jwt.getToken().getTokenValue();
    }

    /** Turns an HTTP error of a provider into a ProviderException. */
    private static <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (DecodeException error) {
            throw invalid("response");
        } catch (FeignException error) {
            throw new ProviderException(switch (error.status()) {
                case 401 -> ProviderException.Kind.UNAUTHORIZED;
                case 403 -> ProviderException.Kind.FORBIDDEN;
                case 404 -> ProviderException.Kind.NOT_FOUND;
                case 422 -> ProviderException.Kind.INVALID_DATA;
                default -> ProviderException.Kind.UNAVAILABLE; // 5xx, timeout (-1) or connection refused
            });
        }
    }

    private static UUID uuid(String value, String field) {
        if (value != null) {
            try {
                UUID parsed = UUID.fromString(value);
                if (parsed.toString().equalsIgnoreCase(value)) {
                    return parsed;
                }
            } catch (IllegalArgumentException ignored) {
                // Not a UUID: refused below.
            }
        }
        throw invalid(field);
    }

    private static void requireId(UUID expected, String actual, String field) {
        if (!expected.equals(uuid(actual, field))) {
            throw invalid(field);
        }
    }

    private static void requireCoordinate(BigDecimal actual, BigDecimal requested, String field) {
        if (actual == null || actual.compareTo(requested) != 0) {
            throw invalid(field);
        }
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw invalid(field);
        }
    }

    private static void requireDate(LocalDate day, LocalDate from, LocalDate to, Map<LocalDate, ?> rows) {
        if (day == null || day.isBefore(from) || day.isAfter(to) || rows.containsKey(day)) {
            throw invalid(day == null ? "date" : "date " + day);
        }
    }

    private static <T> List<T> orEmpty(List<T> values) {
        return values == null ? List.of() : values;
    }

    private static ProviderException invalid(String field) {
        return new ProviderException(ProviderException.Kind.INVALID_DATA, List.of(field));
    }
}
