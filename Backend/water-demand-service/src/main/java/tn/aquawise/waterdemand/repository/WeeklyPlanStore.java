package tn.aquawise.waterdemand.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tn.aquawise.waterdemand.dto.request.WeeklyPlanRequest;
import tn.aquawise.waterdemand.dto.response.WeeklyPlanResponse;
import tn.aquawise.waterdemand.entity.DailyEstimate;
import tn.aquawise.waterdemand.entity.WeekEstimate;
import tn.aquawise.waterdemand.entity.WeekPlan;
import tn.aquawise.waterdemand.exception.ApiException;
import tn.aquawise.waterdemand.messaging.event.WaterPlanEvent;
import tn.aquawise.waterdemand.messaging.publisher.PlanOutbox;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Database access for weekly plans: week_plan (identity) → week_estimate (revisions) → daily_estimate (days).
 * save() writes the plan, its days and its outbox event in ONE transaction: all are saved, or none.
 */
@Repository
public class WeeklyPlanStore {

    /** One revision with its plan and its days, as read from the database. */
    public record Revision(WeekPlan plan, WeekEstimate estimate, List<DailyEstimate> days) {}

    private final EntityManager database;
    private final PlanOutbox outbox;

    public WeeklyPlanStore(EntityManager database, PlanOutbox outbox) {
        this.database = database;
        this.outbox = outbox;
    }

    @Transactional
    public Revision save(String owner, WeeklyPlanRequest request, LocalDate end, UUID plotId, UUID farmId,
                         WeeklyPlanResponse.Inputs inputs, List<WeeklyPlanResponse.Day> days, boolean demoData) {
        byte[] ownerKey = WeekPlan.ownerKey(owner);
        // The unique key (owner, planting, start date) makes two parallel first requests share one plan.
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

        // The row lock makes parallel requests take revision numbers one after the other.
        WeekPlan plan = database.createQuery("""
                SELECT p FROM WeekPlan p
                WHERE p.ownerSub = :owner AND p.plantingId = :planting AND p.startDate = :start
                """, WeekPlan.class)
                .setParameter("owner", ownerKey)
                .setParameter("planting", request.plantingId())
                .setParameter("start", request.startDate())
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getSingleResult();
        if (plan.getLatestRevision() == Integer.MAX_VALUE) {
            throw new ApiException(HttpStatus.CONFLICT, "REVISION_LIMIT", "The plan revision limit has been reached.");
        }
        plan.nextRevision();
        plan.restore(); // Calculating a deleted plan again brings it back as a new revision.

        var week = new WeekEstimate(plan, end, plotId, farmId, inputs, demoData);
        database.persist(week);
        database.flush();
        var daily = days.stream().map(day -> new DailyEstimate(week.getId(), day)).toList();
        daily.forEach(database::persist);

        var eventDays = days.stream()
                .map(day -> new WaterPlanEvent.Day(day.date(), day.cropUseM3(), day.grossM3())).toList();
        week.setEventId(outbox.add(WaterPlanEvent.saved(plan.getId(), week.getRevision(), plotId, farmId,
                plan.getPlantingId(), owner, eventDays)));
        return new Revision(plan, week, daily);
    }

    @Transactional(readOnly = true)
    public Optional<WeekPlan> findPlan(UUID planId) {
        return Optional.ofNullable(database.find(WeekPlan.class, planId));
    }

    @Transactional(readOnly = true)
    public Revision latest(WeekPlan plan) {
        return revision(plan, database.createQuery("""
                SELECT w FROM WeekEstimate w WHERE w.planId = :planId AND w.revision = :revision
                """, WeekEstimate.class)
                .setParameter("planId", plan.getId())
                .setParameter("revision", plan.getLatestRevision())
                .getSingleResult());
    }

    /** Every revision of a plan, oldest first. */
    @Transactional(readOnly = true)
    public List<Revision> allRevisions(WeekPlan plan) {
        return database.createQuery("""
                SELECT w FROM WeekEstimate w WHERE w.planId = :planId ORDER BY w.revision
                """, WeekEstimate.class)
                .setParameter("planId", plan.getId())
                .getResultList().stream()
                .map(week -> revision(plan, week))
                .toList();
    }

    /**
     * Soft delete: the plan disappears from the API, its revisions stay in the database (history),
     * and a water.plan.deleted event is saved in the same transaction. Returns the event id.
     */
    @Transactional
    public UUID delete(UUID planId) {
        WeekPlan plan = database.find(WeekPlan.class, planId, LockModeType.PESSIMISTIC_WRITE);
        if (plan == null || plan.isDeleted()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "PLAN_NOT_FOUND", "The water plan was not found.");
        }
        plan.markDeleted();
        WeekEstimate latest = latest(plan).estimate();
        return outbox.add(WaterPlanEvent.deleted(plan.getId(), plan.getLatestRevision(), latest.getPlotId(),
                latest.getFarmId(), plan.getPlantingId(), plan.getOwnerSub()));
    }

    /** Latest plans of one owner for one plot, newest start date first (at most 20). Deleted plans are hidden. */
    @Transactional(readOnly = true)
    public List<WeekPlan> plansOfPlot(String owner, UUID plotId) {
        return database.createQuery("""
                SELECT DISTINCT p FROM WeekPlan p, WeekEstimate w
                WHERE w.planId = p.id AND w.plotId = :plot AND p.ownerSub = :owner AND p.deletedAt IS NULL
                ORDER BY p.startDate DESC
                """, WeekPlan.class)
                .setParameter("plot", plotId)
                .setParameter("owner", WeekPlan.ownerKey(owner))
                .setMaxResults(20)
                .getResultList();
    }

    private Revision revision(WeekPlan plan, WeekEstimate week) {
        List<DailyEstimate> days = database.createQuery("""
                SELECT d FROM DailyEstimate d WHERE d.weekId = :weekId ORDER BY d.estimateDate
                """, DailyEstimate.class)
                .setParameter("weekId", week.getId())
                .getResultList();
        return new Revision(plan, week, days);
    }
}
