package tn.aquawise.waterdemand.weekly;

import tn.aquawise.waterdemand.PlanOutbox;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@Repository
class WeeklyPlanStore {
    private static final List<String> LIMITS = List.of(
            "Reference crop water use, not a pumping order.",
            "Forecast rain is shown, not subtracted.",
            "No soil water balance: it does not say when to irrigate.");

    private final EntityManager database;
    private final PlanOutbox outbox;

    WeeklyPlanStore(EntityManager database, PlanOutbox outbox) {
        this.database = database;
        this.outbox = outbox;
    }

    @Transactional
    public WeeklyPlan save(String owner, WeeklyPlan.Request request, LocalDate end,
                           WeeklyPlanProvider.Planting planting, WeeklyPlan.Inputs inputs,
                           List<WeeklyPlan.Day> days, boolean demoData) {
        byte[] ownerKey = ownerBytes(owner);
        // The unique business key serializes both the first creation and subsequent revisions.
        database.createNativeQuery("""
                INSERT INTO week_plan (plan_id, owner_sub, planting_id, start_date, latest_revision)
                VALUES (:id, :owner, :planting, :start, 0)
                ON DUPLICATE KEY UPDATE latest_revision = latest_revision
                """)
                .setParameter("id", UUID.randomUUID().toString())
                .setParameter("owner", ownerKey)
                .setParameter("planting", request.plantingId().toString())
                .setParameter("start", request.startDate())
                .executeUpdate();

        PlanIdentity plan = database.createQuery("""
                SELECT p FROM PlanIdentity p
                WHERE p.ownerSub = :owner AND p.plantingId = :planting AND p.startDate = :start
                """, PlanIdentity.class)
                .setParameter("owner", ownerKey)
                .setParameter("planting", request.plantingId())
                .setParameter("start", request.startDate())
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getSingleResult();
        if (plan.latestRevision == Integer.MAX_VALUE) {
            throw new WeeklyPlanException(HttpStatus.CONFLICT, "REVISION_LIMIT", "The plan revision limit has been reached.");
        }
        plan.latestRevision++;
        var week = new WeekEstimate(plan, end, planting, inputs, demoData);
        database.persist(week);
        database.flush();
        var daily = days.stream().map(day -> new DailyEstimate(week.id, day)).toList();
        daily.forEach(database::persist);
        week.eventId = outbox.add(new PlanOutbox.Plan(plan.id, week.revision, week.plotId, week.farmId, plan.plantingId, owner,
                days.stream().map(day -> new PlanOutbox.Day(day.date(), day.cropUseM3(), day.grossM3())).toList()));
        return response(plan, week, daily);
    }

    /** Event of the latest revision, to send after the commit. */
    @Transactional(readOnly = true)
    public UUID event(UUID planId) {
        return database.createQuery("SELECT w.eventId FROM WeekEstimate w WHERE w.planId = :planId ORDER BY w.revision DESC", UUID.class)
                .setParameter("planId", planId).setMaxResults(1).getSingleResult();
    }

    /** Latest revision of each plan of one plot, newest start date first. */
    @Transactional(readOnly = true)
    public List<WeeklyPlan> ofPlot(String owner, UUID plotId) {
        return database.createQuery("""
                SELECT DISTINCT p FROM PlanIdentity p, WeekEstimate w
                WHERE w.planId = p.id AND w.plotId = :plot AND p.ownerSub = :owner ORDER BY p.startDate DESC
                """, PlanIdentity.class).setParameter("plot", plotId).setParameter("owner", ownerBytes(owner))
                .setMaxResults(20).getResultList().stream().map(plan -> get(owner, plan.id)).toList();
    }

    @Transactional(readOnly = true)
    public WeeklyPlan get(String owner, UUID id) {
        PlanIdentity plan = database.find(PlanIdentity.class, id);
        if (plan == null) {
            throw new WeeklyPlanException(HttpStatus.NOT_FOUND, "PLAN_NOT_FOUND", "The water plan was not found.");
        }
        if (!Arrays.equals(plan.ownerSub, ownerBytes(owner))) {
            throw new WeeklyPlanException(HttpStatus.FORBIDDEN, "PLAN_NOT_OWNED", "This water plan belongs to another user.");
        }

        WeekEstimate week = database.createQuery("""
                SELECT w FROM WeekEstimate w WHERE w.planId = :planId AND w.revision = :revision
                """, WeekEstimate.class)
                .setParameter("planId", plan.id)
                .setParameter("revision", plan.latestRevision)
                .getSingleResult();
        List<DailyEstimate> days = database.createQuery("""
                SELECT d FROM DailyEstimate d WHERE d.weekId = :weekId ORDER BY d.estimateDate
                """, DailyEstimate.class)
                .setParameter("weekId", week.id)
                .getResultList();
        return response(plan, week, days);
    }

    private static WeeklyPlan response(PlanIdentity plan, WeekEstimate week, List<DailyEstimate> rows) {
        List<WeeklyPlan.Day> days = rows.stream().map(DailyEstimate::toDay).toList();
        boolean grossKnown = week.efficiencyFraction != null;
        var inputs = new WeeklyPlan.Inputs(decimal(week.areaM2), decimal(week.efficiencyFraction),
                grossKnown ? "DECLARED" : "UNKNOWN", week.cropCode, week.cropProfileVersion, week.weatherProvider,
                week.weatherFetchedAt, week.weatherStale, "FORECAST");
        var totals = new WeeklyPlan.Totals(sum(days, WeeklyPlan.Day::etcMm), sum(days, WeeklyPlan.Day::cropUseM3),
                grossKnown ? sum(days, WeeklyPlan.Day::grossM3) : null, sum(days, WeeklyPlan.Day::rainMm),
                grossKnown ? "ESTIMATED" : "UNKNOWN");
        return new WeeklyPlan(plan.id, week.revision, plan.plantingId, week.plotId, week.farmId, week.methodVersion,
                inputs, days, totals, "ESTIMATED", LIMITS, week.demoData);
    }

    private static BigDecimal sum(List<WeeklyPlan.Day> days, Function<WeeklyPlan.Day, BigDecimal> field) {
        return decimal(days.stream().map(field).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    static BigDecimal decimal(BigDecimal value) {
        if (value == null) {
            return null;
        }
        BigDecimal normalized = value.stripTrailingZeros();
        return normalized.scale() < 0 ? normalized.setScale(0) : normalized;
    }

    private static byte[] ownerBytes(String owner) {
        return owner.getBytes(StandardCharsets.UTF_8);
    }
}
