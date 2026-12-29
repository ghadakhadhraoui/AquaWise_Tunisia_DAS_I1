package tn.aquawise.journal;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** The answer for one leaf photo. The photo itself is not stored. */
@Entity
@Table(name = "leaf_check")
class LeafCheck {
    @Id public UUID id = UUID.randomUUID();
    @Column(nullable = false) public UUID plotId;
    @com.fasterxml.jackson.annotation.JsonIgnore public String ownerSub;
    @Column(nullable = false, length = 40) public String cropCode;
    @Column(length=100) public String candidateLabel;
    @Column(precision=7,scale=5) public BigDecimal confidence;
    @Column(nullable = false, length = 20) public String status = "UNCERTAIN";
    public BigDecimal greenPercent;
    public BigDecimal yellowPercent;
    public BigDecimal brownPercent;
    @Column(length = 500) public String message;
    @Column(length = 40) public String modelName = "colour-measure";
    @Column(length = 20) public String modelVersion = "2.0";
    @Column(nullable = false) public Instant createdAt = Instant.now();
}

interface LeafCheckRepository extends JpaRepository<LeafCheck, UUID> {
    List<LeafCheck> findTop20ByPlotIdOrderByCreatedAtDesc(UUID plotId);
}
