package tn.aquawise.farmplot.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.aquawise.farmplot.entity.Farm;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FarmRepository extends JpaRepository<Farm, Long> {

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