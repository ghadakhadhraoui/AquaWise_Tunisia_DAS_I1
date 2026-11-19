# MS4 Water Demand Estimates

Initialized Spring Boot service. Targets Java 17 and retains Spring Boot 4.0.9. Port 8084.

```powershell
mvn -f Backend/water-demand-service/pom.xml clean verify
mvn -f Backend/water-demand-service/pom.xml spring-boot:run
```

Run from the repository root on the migration branch. Open http://localhost:8084/hello for `Hello from MS4`, or /actuator/health. Stop the previous process before restarting on the same port.

PROPOSED database water_estimate_db uses MySQL and JPA for ownership and local transactions. No database or security wiring is implemented. Domain models and business APIs are design documents. See [contract](../../Documentation/API-Contracts/water-demand-service.md), [handbook](../../Documentation/References/04_MS4_Water_Demand_Estimates_Student_Handbook.md) and [verification](../../Documentation/VERIFICATION.md).
