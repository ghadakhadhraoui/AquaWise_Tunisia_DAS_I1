package tn.aquawise.journal;

import jakarta.persistence.*;
import java.time.*;
import java.util.*;
import java.math.BigDecimal;
import org.springframework.data.jpa.repository.JpaRepository;

/** Keep the latest revision of each plan so shortening a week can uncover a different plan. */
@Entity
@Table(uniqueConstraints=@UniqueConstraint(columnNames={"plan_id","plan_date"}))
class PlanCandidate {
    @Id @GeneratedValue UUID id;
    @Column(name="plan_id") UUID planId;
    UUID plotId;
    @Column(name="plan_date") LocalDate date;
    Instant plannedAt;
    int revision;
    @Column(precision=20,scale=8) BigDecimal grossM3;
    @Column(precision=20,scale=8) BigDecimal cropUseM3;
}
interface CandidateRepository extends JpaRepository<PlanCandidate, UUID> {
    List<PlanCandidate> findByPlanId(UUID planId);
    Optional<PlanCandidate> findFirstByPlotIdAndDateOrderByPlannedAtDescPlanIdDesc(UUID plotId, LocalDate date);
}
