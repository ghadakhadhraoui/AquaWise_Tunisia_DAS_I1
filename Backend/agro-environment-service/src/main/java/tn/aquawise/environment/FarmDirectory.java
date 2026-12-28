package tn.aquawise.environment;

import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** The places a farmer can look at: two demonstration farms, and the farmer's own plots from MS1. */
@Service
public class FarmDirectory {
    private static final Logger LOG = LoggerFactory.getLogger(FarmDirectory.class);
    private static final List<FarmReference> DEMO = List.of(
            new FarmReference(UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1"),
                    UUID.fromString("11111111-1111-4111-8111-111111111111"),
                    "Olive Grove — Demo", "Kairouan, Tunisia", new BigDecimal("35.6781"), new BigDecimal("10.0963"), true),
            new FarmReference(UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa2"),
                    UUID.fromString("22222222-2222-4222-8222-222222222222"),
                    "Green Valley — Demo", "Béja, Tunisia", new BigDecimal("36.7333"), new BigDecimal("9.1833"), true));

    private final FarmPlotClient ms1;
    private final PlotReferenceRepository saved;
    private final org.springframework.transaction.support.TransactionTemplate newTransaction;

    FarmDirectory(FarmPlotClient ms1, PlotReferenceRepository saved,
                  org.springframework.transaction.PlatformTransactionManager transactions) {
        this.newTransaction = new org.springframework.transaction.support.TransactionTemplate(transactions);
        this.newTransaction.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.ms1 = ms1;
        this.saved = saved;
    }

    /** The demonstration farms stay available when MS1 does not answer. */
    public List<FarmReference> findAll() {
        List<FarmReference> places = new ArrayList<>(DEMO);
        String token = CurrentUser.bearer();
        if (token == null) return places;
        try {
            for (var farm : ms1.farms(token)) {
                for (var plot : ms1.plots(farm.id(), token)) {
                    if (!plot.archived() && plot.latitude() != null && plot.longitude() != null) {
                        places.add(reference(plot, farm.name()));
                    }
                }
            }
        } catch (RuntimeException error) {
            LOG.warn("MS1 plots are not available now: {}", error.getMessage());
        }
        return places;
    }

    /** For a real plot, MS1 decides whether this user may see it. */
    public FarmReference findById(UUID id) {
        return DEMO.stream().filter(farm -> farm.id().equals(id)).findFirst().orElseGet(() -> ownedPlot(id));
    }

    public FarmReference findByPlotId(UUID plotId) {
        return DEMO.stream().filter(farm -> farm.plotId().equals(plotId)).findFirst().orElseGet(() -> ownedPlot(plotId));
    }

    private FarmReference ownedPlot(UUID plotId) {
        String token = CurrentUser.bearer();
        if (token == null) return savedPlot(plotId);
        // One request can need the same plot several times: ask MS1 once.
        var request = RequestContextHolder.getRequestAttributes();
        String key = "plot-" + plotId;
        if (request != null && request.getAttribute(key, RequestAttributes.SCOPE_REQUEST) instanceof FarmReference known) {
            return known;
        }
        FarmPlotClient.Plot plot;
        try {
            plot = ms1.plot(plotId, token);
        } catch (FeignException error) {
            HttpStatus status = switch (error.status()) {
                case 401 -> HttpStatus.UNAUTHORIZED;
                case 403 -> HttpStatus.FORBIDDEN;
                case 404 -> HttpStatus.NOT_FOUND;
                default -> HttpStatus.SERVICE_UNAVAILABLE;
            };
            throw new ResponseStatusException(status, "MS1 did not confirm this plot");
        } catch (RuntimeException error) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "MS1 is unavailable");
        }
        if (plot.latitude() == null || plot.longitude() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This plot has no coordinates in MS1");
        }
        var place = reference(plot, null);
        remember(plot);
        if (request != null) request.setAttribute(key, place, RequestAttributes.SCOPE_REQUEST);
        return place;
    }

    private void remember(FarmPlotClient.Plot plot) {
        var row = saved.findById(plot.id()).orElseGet(PlotReference::new);
        if (plot.name().equals(row.name) && same(plot.latitude(), row.latitude) && same(plot.longitude(), row.longitude)) return;
        row.plotId = plot.id();
        row.name = plot.name();
        row.latitude = plot.latitude();
        row.longitude = plot.longitude();
        try {
            newTransaction.executeWithoutResult(status -> saved.save(row));
        } catch (org.springframework.dao.DataIntegrityViolationException error) {
            // The page asks for the weather and the forecast together: the other request saved this plot first.
        }
    }

    private static boolean same(BigDecimal left, BigDecimal right) {
        return left == null || right == null ? Objects.equals(left, right) : left.compareTo(right) == 0;
    }

    private FarmReference savedPlot(UUID plotId) {
        return saved.findById(plotId)
                .map(row -> new FarmReference(row.plotId, row.plotId, row.name, "MS1 plot", row.latitude, row.longitude, false))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown farm or plot"));
    }

    private static FarmReference reference(FarmPlotClient.Plot plot, String farmName) {
        return new FarmReference(plot.id(), plot.id(), plot.name(), farmName == null ? "MS1 plot" : farmName,
                plot.latitude(), plot.longitude(), false);
    }

    /** For an MS1 plot, both identifiers are the plot identifier. */
    public record FarmReference(UUID id, UUID plotId, String name, String location,
                                BigDecimal latitude, BigDecimal longitude, boolean demoData) { }
}
