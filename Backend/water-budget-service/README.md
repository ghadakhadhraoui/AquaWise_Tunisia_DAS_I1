# MS5 Seasonal Water Budget & Supply

Initialized Spring Boot service. Java 21 and Spring Boot 4.0.9 are retained from the existing project. Port 8085.

```powershell
mvn -f Backend/water-budget-service/pom.xml clean verify
mvn -f Backend/water-budget-service/pom.xml spring-boot:run
```

Run from the repository root on the migration branch. Open http://localhost:8085/hello for `Hello from MS5`, or /actuator/health. Stop the previous process before restarting on the same port.

PROPOSED database supply_db uses MySQL and JPA for ownership and local transactions. No database or security wiring is implemented. Domain models and business APIs are design documents. See [contract](../../Documentation/API-Contracts/water-budget-service.md), [handbook](../../Documentation/References/05_MS5_Seasonal_Water_Budget_and_Supply_Student_Handbook.md) and [verification](../../Documentation/VERIFICATION.md).
