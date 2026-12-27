package tn.aquawise.waterbudget.supply;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryRepository extends JpaRepository<Delivery, UUID> {
    List<Delivery> findBySourceIdOrderByExpectedDate(Long sourceId);
    void deleteBySourceId(Long sourceId);
}
