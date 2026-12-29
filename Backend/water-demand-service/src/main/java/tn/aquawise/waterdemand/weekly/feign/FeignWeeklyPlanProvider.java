package tn.aquawise.waterdemand.weekly.feign;

import feign.FeignException;
import feign.codec.DecodeException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import tn.aquawise.waterdemand.weekly.WeeklyPlanProvider;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

@Component
class FeignWeeklyPlanProvider implements WeeklyPlanProvider {
    private final CropSuitabilityClient crops;
    private final FarmPlotClient farms;
    private final AgroEnvironmentClient environment;

    FeignWeeklyPlanProvider(CropSuitabilityClient crops, FarmPlotClient farms, AgroEnvironmentClient environment) {
        this.crops = crops;
        this.farms = farms;
        this.environment = environment;
    }

    @Override
    public Planting planting(UUID plantingId, LocalDate from, LocalDate to, String ownerSub) {
        String token = bearer(ownerSub);
        var reply = call(() -> crops.getKc(plantingId, from.toString(), to.toString(), token));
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
    public void verifyPlot(UUID plotId, String ownerSub) {
        String token = bearer(ownerSub);
        var reply = call(() -> farms.getPlot(plotId, token));
        if (reply == null) throw invalid("plot");
        requireId(plotId, reply.id(), "plotId");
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
        var reply = call(() -> environment.getWeather(location.latitude(), location.longitude(),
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

    private static String bearer(String ownerSub) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwt) || !jwt.isAuthenticated()
                || !ownerSub.equals(jwt.getToken().getSubject())) {
            throw new Failure(FailureKind.UNAUTHORIZED);
        }
        return "Bearer " + jwt.getToken().getTokenValue();
    }

    private static <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (DecodeException error) {
            throw invalid("response");
        } catch (FeignException error) {
            throw switch (error.status()) {
                case 401 -> new Failure(FailureKind.UNAUTHORIZED);
                case 403 -> new Failure(FailureKind.FORBIDDEN);
                case 404 -> new Failure(FailureKind.NOT_FOUND);
                case 422 -> new Failure(FailureKind.INVALID_DATA);
                default -> new Failure(FailureKind.UNAVAILABLE);
            };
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
                // Reject identifiers outside the shared UUID-text contract.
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

    private static Failure invalid(String field) {
        return new Failure(FailureKind.INVALID_DATA, List.of(field));
    }
}
