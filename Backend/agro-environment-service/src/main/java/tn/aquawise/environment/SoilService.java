package tn.aquawise.environment;

import jakarta.persistence.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** The soil of one place, kept after the first question: a soil map does not change from day to day. */
@Entity
@Table(name = "soil_estimate", uniqueConstraints = @UniqueConstraint(columnNames = {"latitude", "longitude"}))
class SoilEstimate {
    @Id @GeneratedValue(strategy = GenerationType.UUID) UUID id;
    @Column(nullable = false, precision = 6, scale = 3) BigDecimal latitude;
    @Column(nullable = false, precision = 6, scale = 3) BigDecimal longitude;
    /** Null when the map has no soil near this place. */
    @Column(precision = 4, scale = 1) BigDecimal ph;
    @Column(precision = 4, scale = 1) BigDecimal clayPercent;
    @Column(precision = 4, scale = 1) BigDecimal sandPercent;
    Integer distanceM;
    @Column(nullable = false) Instant fetchedAt;
}

interface SoilEstimateRepository extends JpaRepository<SoilEstimate, UUID> {
    Optional<SoilEstimate> findByLatitudeAndLongitude(BigDecimal latitude, BigDecimal longitude);
}

@Service
class SoilService {
    private static final Logger LOG = LoggerFactory.getLogger(SoilService.class);
    static final String SOURCE = "ISRIC SoilGrids 2.0";
    private final SoilEstimateRepository rows;
    private final SoilGridsClient maps;
    private final boolean demo;
    /** After a failure, the pages stay fast: the server is asked again five minutes later. */
    private volatile Instant nextTry = Instant.MIN;

    SoilService(SoilEstimateRepository rows, SoilGridsClient maps, @Value("${ms2.weather.demo:false}") boolean demo) {
        this.rows = rows;
        this.maps = maps;
        this.demo = demo;
    }

    /** An estimate of a model, or UNKNOWN with its reason. A value is never invented. */
    SoilObservation find(UUID plotId, BigDecimal latitude, BigDecimal longitude) {
        BigDecimal lat = latitude.setScale(3, RoundingMode.HALF_UP), lon = longitude.setScale(3, RoundingMode.HALF_UP); // About 100 m
        var soil = rows.findByLatitudeAndLongitude(lat, lon).orElseGet(() -> ask(lat, lon));
        if (soil == null) return new SoilObservation(plotId, null, null, "SOIL_MAP_NOT_AVAILABLE_NOW", null);
        if (soil.ph == null) return new SoilObservation(plotId, null, null, SOURCE + ": no soil value within 5 km", soil.fetchedAt);
        String distance = soil.distanceM <= 250 ? "" : ", " + BigDecimal.valueOf(soil.distanceM / 1000.0).setScale(1, RoundingMode.HALF_UP) + " km from the plot";
        return new SoilObservation(plotId, texture(soil.clayPercent, soil.sandPercent), soil.ph,
                SOURCE + ", 5-15 cm deep" + distance + " (ESTIMATED)", soil.fetchedAt, soil.clayPercent, soil.sandPercent, "ESTIMATED");
    }

    private SoilEstimate ask(BigDecimal latitude, BigDecimal longitude) {
        if (demo || Instant.now().isBefore(nextTry)) return null;
        var row = new SoilEstimate();
        try {
            maps.find(latitude, longitude).ifPresent(soil -> {
                row.ph = soil.pH();
                row.clayPercent = soil.clayPercent();
                row.sandPercent = soil.sandPercent();
                row.distanceM = soil.distanceM();
            });
        } catch (IllegalArgumentException error) {
            return null;
        } catch (RuntimeException error) {
            LOG.warn("Soil map not available: {}", error.getMessage());
            nextTry = Instant.now().plusSeconds(300);
            return null;
        }
        row.latitude = latitude;
        row.longitude = longitude;
        row.fetchedAt = Instant.now();
        try { rows.save(row); }
        catch (RuntimeException error) { LOG.debug("Soil already saved by another request: {}", error.getMessage()); }
        return row;
    }

    /** FAO classes: fine from 35 % clay, coarse with at least 65 % sand and less than 18 % clay, medium between. */
    static String texture(BigDecimal clay, BigDecimal sand) {
        if (clay.compareTo(BigDecimal.valueOf(35)) >= 0) return "HEAVY";
        return clay.compareTo(BigDecimal.valueOf(18)) < 0 && sand.compareTo(BigDecimal.valueOf(65)) >= 0 ? "LIGHT" : "MEDIUM";
    }
}
