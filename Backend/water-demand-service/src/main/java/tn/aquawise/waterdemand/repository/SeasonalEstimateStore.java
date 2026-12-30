package tn.aquawise.waterdemand.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tn.aquawise.waterdemand.entity.SeasonalEstimate;
import tn.aquawise.waterdemand.entity.SeasonalEstimateMonth;
import tn.aquawise.waterdemand.entity.WeekPlan;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/** Database access for saved seasonal estimates: seasonal_estimate (inputs) → seasonal_estimate_month (results). */
@Repository
public class SeasonalEstimateStore {
    /** The list shows at most this many estimates of a plot, the newest ones. */
    static final int LIST_LIMIT = 100;

    /** One saved estimate with its months, as read from the database. */
    public record Stored(SeasonalEstimate estimate, List<SeasonalEstimateMonth> months) {}

    /** newlyAvailable is false when the same estimate was already saved and visible before this request. */
    public record Saved(Stored stored, boolean newlyAvailable) {}

    private final EntityManager database;

    public SeasonalEstimateStore(EntityManager database) {
        this.database = database;
    }

    /**
     * Saves the estimate and all its months in ONE transaction, or reuses the row with the same content.
     * Two parallel first saves can both arrive at persist(): the unique key (owner_sub, fingerprint) refuses the
     * second one with DataIntegrityViolationException, and its caller then uses reuse().
     */
    @Transactional
    public Saved save(SeasonalEstimate estimate, List<SeasonalEstimateMonth> months) {
        var known = reuse(estimate);
        if (known.isPresent()) {
            return known.get();
        }
        database.persist(estimate);
        database.flush();
        months.forEach(database::persist);
        database.flush();
        return new Saved(new Stored(estimate, months), true);
    }

    /** Finds the saved estimate with the same owner and content. A deleted one is brought back. */
    @Transactional
    public Optional<Saved> reuse(SeasonalEstimate same) {
        // Only the id is read first. The locked read below then sees the latest committed row.
        var ids = database.createQuery("""
                SELECT e.id FROM SeasonalEstimate e WHERE e.ownerSub = :owner AND e.fingerprint = :fingerprint
                """, UUID.class)
                .setParameter("owner", same.getOwnerSub())
                .setParameter("fingerprint", same.getFingerprint())
                .getResultList();
        if (ids.isEmpty()) {
            return Optional.empty();
        }
        SeasonalEstimate saved = database.find(SeasonalEstimate.class, ids.get(0), LockModeType.PESSIMISTIC_WRITE);
        boolean wasDeleted = saved.isDeleted();
        if (wasDeleted) {
            saved.restore(same.getLabel());
        }
        return Optional.of(new Saved(withMonths(saved), wasDeleted));
    }

    @Transactional(readOnly = true)
    public Optional<Stored> find(UUID id) {
        return Optional.ofNullable(database.find(SeasonalEstimate.class, id)).map(this::withMonths);
    }

    /** The saved estimates of one owner for one plot, newest first. Deleted estimates are hidden. */
    @Transactional(readOnly = true)
    public List<Stored> ofPlot(String owner, UUID plotId) {
        var estimates = database.createQuery("""
                SELECT e FROM SeasonalEstimate e
                WHERE e.ownerSub = :owner AND e.plotId = :plot AND e.deletedAt IS NULL
                ORDER BY e.createdAt DESC, e.id
                """, SeasonalEstimate.class)
                .setParameter("owner", WeekPlan.ownerKey(owner))
                .setParameter("plot", plotId)
                .setMaxResults(LIST_LIMIT)
                .getResultList();
        if (estimates.isEmpty()) {
            return List.of();
        }
        // One query for all the months, instead of one query per estimate.
        Map<UUID, List<SeasonalEstimateMonth>> months = months(estimates.stream().map(SeasonalEstimate::getId).toList())
                .stream().collect(Collectors.groupingBy(SeasonalEstimateMonth::getEstimateId));
        return estimates.stream().map(estimate -> new Stored(estimate, months.get(estimate.getId()))).toList();
    }

    /** Soft delete: the rows stay in the database. Returns false when the estimate was already deleted. */
    @Transactional
    public boolean delete(UUID id) {
        SeasonalEstimate estimate = database.find(SeasonalEstimate.class, id, LockModeType.PESSIMISTIC_WRITE);
        if (estimate == null || estimate.isDeleted()) {
            return false;
        }
        estimate.markDeleted();
        return true;
    }

    private Stored withMonths(SeasonalEstimate estimate) {
        return new Stored(estimate, months(List.of(estimate.getId())));
    }

    private List<SeasonalEstimateMonth> months(List<UUID> estimateIds) {
        return database.createQuery("""
                SELECT m FROM SeasonalEstimateMonth m WHERE m.estimateId IN :ids ORDER BY m.estimateMonth
                """, SeasonalEstimateMonth.class)
                .setParameter("ids", estimateIds)
                .getResultList();
    }
}
