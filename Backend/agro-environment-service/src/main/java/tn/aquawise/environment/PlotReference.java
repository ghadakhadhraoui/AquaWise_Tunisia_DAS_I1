package tn.aquawise.environment;

import jakarta.persistence.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigDecimal;
import java.util.UUID;

/** Name and place of an MS1 plot, saved after an ownership check. The hourly forecast check has no user token. */
@Entity
@Table(name = "plot_reference")
class PlotReference {
    @Id UUID plotId;
    @Column(nullable = false) String name;
    @Column(precision = 9, scale = 6) BigDecimal latitude;
    @Column(precision = 9, scale = 6) BigDecimal longitude;
}

interface PlotReferenceRepository extends JpaRepository<PlotReference, UUID> { }
