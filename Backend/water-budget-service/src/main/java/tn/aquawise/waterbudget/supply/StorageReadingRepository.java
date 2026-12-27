package tn.aquawise.waterbudget.supply;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StorageReadingRepository extends JpaRepository<StorageReading, UUID> {
    Optional<StorageReading> findFirstBySourceIdOrderByReadAtDesc(Long sourceId);
    void deleteBySourceId(Long sourceId);
}
