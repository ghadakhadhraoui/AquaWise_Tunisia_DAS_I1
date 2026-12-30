package tn.aquawise.farmplot.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.aquawise.farmplot.entity.Farm;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FarmRepository extends JpaRepository<Farm, Long> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select f from Farm f where f.publicId = :id")
    Optional<Farm> lockForArea(@org.springframework.data.repository.query.Param("id") UUID id);

    @org.springframework.data.jpa.repository.Query("select f.areaM2 from Farm f where f.publicId = :id")
    java.math.BigDecimal currentArea(@org.springframework.data.repository.query.Param("id") UUID id);

    Optional<Farm> findByPublicId(UUID publicId);

    List<Farm> findAllByOwnerSub(String ownerSub);

    Optional<Farm> findByPublicIdAndOwnerSub(
            UUID publicId,
            String ownerSub
    );

    Optional<Farm> findByIdAndOwnerSub(
            Long id,
            String ownerSub
    );
}