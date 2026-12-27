package tn.aquawise.environment.alerts;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Alerts saved before owners existed belong to nobody. They go to the first farmer who opens MS2, once. */
@Component
public class OwnerBackfill {
    private final EntityManager database;
    private volatile boolean done;

    OwnerBackfill(EntityManager database) { this.database = database; }

    @Transactional
    public void claimFor(String owner) {
        if (done) return;
        for (String table : List.of("AlertRule", "EnvironmentalAlert", "ForecastAlert", "Notification")) {
            database.createQuery("update " + table + " row set row.ownerSub = :owner where row.ownerSub is null")
                    .setParameter("owner", owner).executeUpdate();
        }
        done = true;
    }
}
