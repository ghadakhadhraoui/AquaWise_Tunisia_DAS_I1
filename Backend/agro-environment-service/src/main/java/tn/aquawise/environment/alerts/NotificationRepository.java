package tn.aquawise.environment.alerts;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    List<Notification> findByPlotIdOrderByCreatedAtDesc(UUID plotId);
    List<Notification> findByAlertIdIn(Collection<UUID> alertIds);
    List<Notification> findByForecastAlertId(UUID forecastAlertId);
    /** Forecast notices saved before the link existed: only their title says which alert made them. */
    @org.springframework.data.jpa.repository.Query("""
            SELECT n FROM Notification n WHERE n.forecastAlertId IS NULL AND n.ownerSub = :owner AND n.farmId = :farmId AND n.title = :title
            AND NOT EXISTS (SELECT 1 FROM EnvironmentalAlert a WHERE a.id = n.alertId)""")
    List<Notification> oldForecastNotices(String owner, UUID farmId, String title);
}
