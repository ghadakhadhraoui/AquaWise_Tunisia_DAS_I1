package tn.aquawise.waterbudget.supply;

import com.fasterxml.jackson.annotation.JsonInclude;
import feign.FeignException;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.aquawise.waterbudget.client.SeasonClient;
import tn.aquawise.waterbudget.model.WaterSource;
import tn.aquawise.waterbudget.repository.WaterSourceRepository;

@Service
class SupplyService {
    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");
    private final WaterSourceRepository sources;
    private final DeliveryRepository deliveries;
    private final StorageReadingRepository readings;
    private final PlanDayRepository plans;
    private final RecordedUse records;
    private final SeasonClient demand;

    SupplyService(WaterSourceRepository sources, DeliveryRepository deliveries, StorageReadingRepository readings,
                  PlanDayRepository plans, RecordedUse records, SeasonClient demand) {
        this.sources = sources; this.deliveries = deliveries; this.readings = readings;
        this.plans = plans; this.records = records; this.demand = demand;
    }

    record Source(Long id, String name, boolean hasStorage, Double capacityM3, Double flowLps) {}
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record DeliveryLine(UUID id, LocalDate expectedDate, BigDecimal expectedVolumeM3, LocalDate receivedDate, BigDecimal receivedVolumeM3,
                        String volumeKind, BigDecimal durationMin, BigDecimal flowLps, String status, long daysLate) {}
    record Reading(BigDecimal volumeM3, Instant readAt, String kind) {}
    record Demand(LocalDate from, LocalDate to, BigDecimal grossM3, String resultKind) {}
    /** Without storage there is no projection: no balance and no date, only the planned demand for context. */
    record Status(UUID farmId, Source source, List<DeliveryLine> deliveries, Reading latestReading, StorageProjection storageProjection,
                  Demand plannedDemandContext, List<String> notes) {}

    record Month(String month, Integer seasonDays, BigDecimal lowM3, BigDecimal typicalM3, BigDecimal highM3,
                 BigDecimal declaredDeliveriesM3, int deliveriesWithUnknownVolume) {}
    record Season(UUID plantingId, UUID farmId, String cropCode, String status, String volumeBasis, List<Month> months,
                  Reading latestReading, String climateSource, Boolean demoData, List<String> notes) {}

    @Transactional
    public Delivery expect(String owner, SupplyController.NewDelivery input) {
        var delivery = new Delivery();
        delivery.sourceId = source(owner, input.farmId(), input.sourceId()).getId();
        delivery.ownerSub = owner;
        delivery.expectedDate = input.expectedDate();
        delivery.expectedVolumeM3 = input.expectedVolumeM3();
        return deliveries.save(delivery);
    }

    public List<Delivery> deliveries(String owner, UUID farmId) {
        return deliveries.findBySourceIdOrderByExpectedDate(source(owner, farmId, null).getId());
    }

    @Transactional
    public Delivery receive(String owner, UUID id, SupplyController.Received input) {
        var delivery = delivery(owner, id);
        if (input.receivedDate().isAfter(today())) throw error(HttpStatus.BAD_REQUEST, "The delivery cannot be received in the future");
        delivery.receive(input.receivedDate(), input.volumeM3(), input.durationMin(), input.flowLps());
        return deliveries.save(delivery);
    }

    @Transactional
    public void delete(String owner, UUID id) { deliveries.delete(delivery(owner, id)); }

    @Transactional
    public StorageReading read(String owner, SupplyController.NewReading input) {
        var source = source(owner, input.farmId(), input.sourceId());
        if (!source.isHasStorage()) throw error(HttpStatus.UNPROCESSABLE_CONTENT, "This source has no storage: there is no level to enter");
        if (source.getCapacityM3() != null && input.volumeM3().doubleValue() > source.getCapacityM3())
            throw error(HttpStatus.BAD_REQUEST, "The level is above the capacity of the basin (" + source.getCapacityM3() + " m3)");
        Instant at = input.readAt() == null ? Instant.now() : input.readAt();
        if (at.isAfter(Instant.now().plusSeconds(300))) throw error(HttpStatus.BAD_REQUEST, "The reading cannot be in the future");
        var saved = readings.save(new StorageReading(source.getId(), at, input.volumeM3()));
        var newest = readings.findFirstBySourceIdOrderByReadAtDesc(source.getId()).orElse(saved);
        source.setCurrentLevelM3(newest.volumeM3.doubleValue());
        sources.save(source);
        return saved;
    }

    public Status status(String owner, UUID farmId) {
        var source = source(owner, farmId, null);
        LocalDate today = today();
        var turns = deliveries.findBySourceIdOrderByExpectedDate(source.getId());
        var lines = turns.stream().map(d -> new DeliveryLine(d.id, d.expectedDate, d.expectedVolumeM3, d.receivedDate, d.receivedVolumeM3,
            d.volumeKind, d.durationMin, d.flowLps, d.status(today), d.daysLate(today))).toList();
        List<String> notes = new ArrayList<>(List.of("Only the source you entered is counted."));
        var info = new Source(source.getId(), source.getName(), source.isHasStorage(), source.getCapacityM3(), source.getFlowLps());
        if (!source.isHasStorage()) {
            notes.add("No storage declared: no balance and no run-out date are shown.");
            notes.add("The planned demand is shown for context only.");
            return new Status(farmId, info, lines, null, null, plannedDemand(owner, farmId, today), notes);
        }
        var latest = readings.findFirstBySourceIdOrderByReadAtDesc(source.getId()).orElse(null);
        var reading = latest == null ? null : new StorageProjection.Reading(LocalDate.ofInstant(latest.readAt, TUNIS), latest.volumeM3);
        LocalDate from = reading == null ? today : reading.date();
        List<StorageProjection.Inflow> inflows = new ArrayList<>();
        for (var turn : turns) {
            if (latest != null && from.equals(turn.receivedDate)
                    && (turn.confirmedAt == null || !turn.confirmedAt.isAfter(latest.readAt))) continue;
            if (turn.receivedDate != null) inflows.add(new StorageProjection.Inflow(turn.receivedDate, turn.receivedVolumeM3, true));
            else inflows.add(new StorageProjection.Inflow(turn.expectedDate, turn.expectedVolumeM3, false));
        }
        var projection = StorageProjection.of(reading, source.getCapacityM3() == null ? null : BigDecimal.valueOf(source.getCapacityM3()),
            newestPlans(owner, farmId, from), records.since(owner, farmId, from).stream()
                .map(r -> latest == null ? r : r.afterReading(from, latest.readAt)).toList(), inflows, today);
        notes.add("On the reading date, only withdrawals logged and deliveries confirmed after the reading change the balance. Earlier entries are included in the reading.");
        notes.add("This projection is true only if your entries are true.");
        if (projection.assumedDays() > 0) notes.add(projection.assumedDays() + " past day(s) without a record: the plan was used.");
        if (projection.daysWithoutPlan() > 0) notes.add(projection.daysWithoutPlan() + " day(s) without a plan or a record were counted as no use.");
        if (inflows.stream().anyMatch(i -> i.volumeM3() == null)) notes.add("A delivery with an unknown volume is not added to the stock.");
        return new Status(farmId, info, lines, view(latest), projection, null, notes);
    }

    /** MS5 never computes a crop need: without MS4, the season has no numbers. */
    public Season season(String owner, UUID plantingId, YearMonth from, int months, String token) {
        YearMonth first = from == null ? YearMonth.from(today()) : from;
        Map<String, SeasonClient.Season> scenarios = new LinkedHashMap<>();
        try {
            for (String name : List.of("LOW", "TYPICAL", "HIGH"))
                scenarios.put(name, demand.season(new SeasonClient.Request(plantingId, name, first.toString(), months), token));
        } catch (FeignException error) {
            switch (error.status()) {
                case 400 -> throw error(HttpStatus.BAD_REQUEST, "MS4 refused this request");
                case 401 -> throw error(HttpStatus.UNAUTHORIZED, "A valid token is required");
                case 403 -> throw error(HttpStatus.FORBIDDEN, "This planting belongs to another farmer");
                case 404 -> throw error(HttpStatus.NOT_FOUND, "Planting not found");
                case 422 -> throw error(HttpStatus.UNPROCESSABLE_CONTENT, "No scenario for these months: check the season of the crop and the location of the plot");
                default -> { return unavailable(plantingId, error); }
            }
        } catch (RuntimeException error) { // No instance of MS4 in Eureka
            return unavailable(plantingId, error);
        }
        var typical = scenarios.get("TYPICAL");
        var source = sources.findByFarmId(typical.farmId()).filter(s -> owner.equals(s.getOwnerSub())).orElse(null);
        List<Delivery> turns = source == null ? List.of() : deliveries.findBySourceIdOrderByExpectedDate(source.getId());
        boolean gross = typical.months().stream().allMatch(month -> month.grossM3() != null);
        List<Month> result = new ArrayList<>();
        for (int i = 0; i < typical.months().size(); i++) {
            var month = typical.months().get(i);
            var ofMonth = turns.stream().filter(turn -> YearMonth.from(turn.expectedDate).toString().equals(month.month())).toList();
            result.add(new Month(month.month(), month.seasonDays(), volume(scenarios.get("LOW").months().get(i), gross), volume(month, gross),
                volume(scenarios.get("HIGH").months().get(i), gross),
                ofMonth.stream().map(turn -> turn.expectedVolumeM3).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add),
                (int) ofMonth.stream().filter(turn -> turn.expectedVolumeM3 == null).count()));
        }
        List<String> notes = new ArrayList<>(List.of("Low, typical and high come from past years. They are not a weather prediction.",
            "Declared deliveries next to a demand do not say that the crop has enough water."));
        if (!gross) notes.add("The irrigation efficiency of the plot is unknown: the volumes are the crop use, without losses.");
        var latest = source == null || !source.isHasStorage() ? null : readings.findFirstBySourceIdOrderByReadAtDesc(source.getId()).orElse(null);
        return new Season(plantingId, typical.farmId(), typical.cropCode(), "AVAILABLE", gross ? "GROSS_M3" : "CROP_USE_M3", result,
            view(latest), typical.climateSource(), typical.demoData(), notes);
    }

    private static Season unavailable(UUID plantingId, RuntimeException error) {
        LoggerFactory.getLogger(SupplyService.class).warn("No season scenario from MS4: {}", error.getMessage());
        return new Season(plantingId, null, null, "SCENARIO_UNAVAILABLE", null, List.of(), null, null, null,
            List.of("Season scenario unavailable now. MS5 does not compute it."));
    }

    private Demand plannedDemand(String owner, UUID farmId, LocalDate today) {
        var days = newestPlans(owner, farmId, today);
        if (days.isEmpty()) return null;
        boolean known = days.stream().allMatch(day -> day.grossM3() != null);
        return new Demand(days.stream().map(StorageProjection.Planned::date).min(Comparator.naturalOrder()).get(),
            days.stream().map(StorageProjection.Planned::date).max(Comparator.naturalOrder()).get(),
            known ? days.stream().map(StorageProjection.Planned::grossM3).reduce(BigDecimal.ZERO, BigDecimal::add) : null,
            known ? "ESTIMATED" : "UNKNOWN");
    }

    private List<StorageProjection.Planned> newestPlans(String owner, UUID farmId, LocalDate from) {
        Map<List<Object>, StorageProjection.Planned> newest = new LinkedHashMap<>(); // Rows are sorted: the newer plan replaces the older one
        for (var day : plans.findByFarmIdAndOwnerSubAndDateGreaterThanEqualOrderByDateAscPlannedAtAscPlanIdAsc(farmId, owner, from))
            newest.put(List.of(day.plotId, day.date), new StorageProjection.Planned(day.plotId, day.date, day.grossM3));
        return List.copyOf(newest.values());
    }

    private WaterSource source(String owner, UUID farmId, Long sourceId) {
        if (farmId == null && sourceId == null) throw error(HttpStatus.BAD_REQUEST, "Give farmId or sourceId");
        var source = (farmId != null ? sources.findByFarmId(farmId) : sources.findById(sourceId))
            .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "No water source declared for this farm"));
        if (!owner.equals(source.getOwnerSub())) throw error(HttpStatus.FORBIDDEN, "This water source belongs to another farmer");
        return source;
    }

    private Delivery delivery(String owner, UUID id) {
        var delivery = deliveries.findById(id).orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Delivery not found"));
        if (!owner.equals(delivery.ownerSub)) throw error(HttpStatus.FORBIDDEN, "This delivery belongs to another farmer");
        return delivery;
    }

    private static BigDecimal volume(SeasonClient.Month month, boolean gross) { return gross ? month.grossM3() : month.cropUseM3(); }
    private static Reading view(StorageReading reading) { return reading == null ? null : new Reading(reading.volumeM3, reading.readAt, reading.getKind()); }
    private static LocalDate today() { return LocalDate.now(TUNIS); }
    private static ResponseStatusException error(HttpStatus status, String message) { return new ResponseStatusException(status, message); }
}
