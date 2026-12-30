package tn.aquawise.waterdemand.service;

import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tn.aquawise.waterdemand.calculator.SeasonInputs;
import tn.aquawise.waterdemand.calculator.SeasonMonth;
import tn.aquawise.waterdemand.dto.request.SaveSeasonRequest;
import tn.aquawise.waterdemand.dto.request.SeasonScenario;
import tn.aquawise.waterdemand.dto.response.SavedSeasonResponse;
import tn.aquawise.waterdemand.dto.response.SeasonComparisonResponse;
import tn.aquawise.waterdemand.dto.response.SeasonSummaryResponse;
import tn.aquawise.waterdemand.entity.SeasonalEstimate;
import tn.aquawise.waterdemand.entity.SeasonalEstimateMonth;
import tn.aquawise.waterdemand.entity.WeekEstimate;
import tn.aquawise.waterdemand.exception.ApiException;
import tn.aquawise.waterdemand.repository.SeasonalEstimateStore;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The seasonal estimates that a farmer chose to save. Order of the work in save():
 * 1. check the request; 2. read and check MS3, MS1 and MS2 once; 3. calculate LOW, TYPICAL and HIGH;
 * 4. save everything in one transaction. A failure at steps 1 to 3 saves nothing.
 * The other methods read only the MS4 database: they work after the harvest and when a provider is stopped.
 */
@Service
public class SeasonalHistoryService {
    private static final int LABEL_LIMIT = 100;

    /** newlySaved is false when exactly the same estimate was already in the history. */
    public record SaveResult(SavedSeasonResponse estimate, boolean newlySaved) {}

    private final SeasonEstimateService seasons;
    private final SeasonalEstimateStore store;

    public SeasonalHistoryService(SeasonEstimateService seasons, SeasonalEstimateStore store) {
        this.seasons = seasons;
        this.store = store;
    }

    public SaveResult save(String owner, SaveSeasonRequest request, String token) {
        String label = checkedLabel(request);
        // MS3 and MS1 refuse a planting or a plot that is not of this token (403). No transaction is open here.
        SeasonInputs inputs = seasons.readInputs(request.plantingId(), request.fromMonth(), request.months(), token);
        SeasonInputChecks.completeForHistory(inputs);
        List<SeasonMonth> months = Arrays.stream(SeasonScenario.values())
                .flatMap(scenario -> seasons.calculate(inputs, scenario).stream()).toList();

        var estimate = new SeasonalEstimate(owner, label, request.fromMonth(), request.months(), inputs,
                fingerprint(request, inputs, months));
        var rows = months.stream().map(month -> new SeasonalEstimateMonth(estimate.getId(), month)).toList();
        SeasonalEstimateStore.Saved saved;
        try {
            saved = store.save(estimate, rows);
        } catch (DataIntegrityViolationException | ConcurrencyFailureException race) {
            // A double click: the other request saved the same estimate first. Use its row; else it is a real error.
            saved = store.reuse(estimate).orElseThrow(() -> race);
        }
        return new SaveResult(SeasonalEstimateMapper.toResponse(saved.stored()), saved.newlyAvailable());
    }

    public List<SeasonSummaryResponse> ofPlot(String owner, UUID plotId) {
        return store.ofPlot(owner, plotId).stream().map(SeasonalEstimateMapper::toSummary).toList();
    }

    public SavedSeasonResponse get(String owner, UUID id) {
        return SeasonalEstimateMapper.toResponse(owned(owner, id));
    }

    /** Both estimates must belong to the owner. */
    public SeasonComparisonResponse compare(String owner, UUID firstId, UUID secondId) {
        if (firstId.equals(secondId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SAME_ESTIMATE", "Choose two different estimates.");
        }
        return SeasonalComparison.compare(get(owner, firstId), get(owner, secondId));
    }

    public void delete(String owner, UUID id) {
        owned(owner, id);
        if (!store.delete(id)) {
            throw notFound();
        }
    }

    /** 404 when the estimate does not exist or was deleted, 403 when it belongs to someone else. */
    private SeasonalEstimateStore.Stored owned(String owner, UUID id) {
        var stored = store.find(id).filter(found -> !found.estimate().isDeleted())
                .orElseThrow(SeasonalHistoryService::notFound);
        if (!stored.estimate().isOwnedBy(owner)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ESTIMATE_NOT_OWNED",
                    "This seasonal estimate belongs to another user.");
        }
        return stored;
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "ESTIMATE_NOT_FOUND", "The seasonal estimate was not found.");
    }

    private static String checkedLabel(SaveSeasonRequest request) {
        if (request.plantingId() == null || request.fromMonth() == null || request.months() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SEASON_REQUEST",
                    "Give plantingId, fromMonth (2027-07) and 1 to 12 months.");
        }
        String label = request.label() == null || request.label().isBlank() ? null : request.label().strip();
        if (label != null && label.length() > LABEL_LIMIT) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SEASON_REQUEST",
                    "The label has at most " + LABEL_LIMIT + " characters.");
        }
        return label;
    }

    /**
     * SHA-256 of the period, the inputs and the results. Same content → same text → same fingerprint.
     * The label and the two timestamps are left out: they do not change the estimate.
     */
    static String fingerprint(SaveSeasonRequest request, SeasonInputs inputs, List<SeasonMonth> months) {
        Stream<Object> header = Stream.of(WeekEstimate.METHOD_VERSION, request.fromMonth(), request.months(),
                inputs.plantingId(), inputs.plotId(), inputs.farmId(), inputs.cropCode(), inputs.cropProfileVersion(),
                inputs.kcSource(), inputs.seasonFirstDay(), inputs.seasonLastDay(), text(inputs.areaM2()),
                text(inputs.efficiencyFraction()), text(inputs.latitude()), text(inputs.longitude()),
                inputs.climateProvider(), inputs.climateFromYear(), inputs.climateToYear(), inputs.demoData());
        Stream<Object> results = months.stream().flatMap(month -> Stream.of(month.scenario(), month.month(),
                month.seasonDays(), text(month.pastMonthEt0Mm()), text(month.et0Mm()), text(month.meanKc()),
                text(month.etcMm()), text(month.cropUseM3()), text(month.grossM3())));
        String content = Stream.concat(header, results).map(Object::toString).collect(Collectors.joining("\n"));
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(content.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("Every Java has SHA-256", impossible);
        }
    }

    private static String text(BigDecimal value) {
        return value == null ? "unknown" : value.stripTrailingZeros().toPlainString();
    }
}
