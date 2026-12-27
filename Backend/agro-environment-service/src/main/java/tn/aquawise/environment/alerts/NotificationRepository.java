package tn.aquawise.environment.alerts;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    List<Notification> findByPlotIdOrderByCreatedAtDesc(UUID plotId);
    long countByPlotIdAndReadFalse(UUID plotId);
    long countByReadFalse();
}
