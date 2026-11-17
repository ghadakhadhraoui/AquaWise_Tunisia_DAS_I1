# MS1 Farm & Plot Management

Initialized Spring Boot service. Java 21 and Spring Boot 4.0.9 are retained from the existing project. Port 8081.

```powershell
mvn -f Backend/farm-plot-service/pom.xml clean verify
mvn -f Backend/farm-plot-service/pom.xml spring-boot:run
```

Run from the repository root on the migration branch. Open http://localhost:8081/hello for `Hello from MS1`, or /actuator/health. Stop the previous process before restarting on the same port.

PROPOSED database farm_db uses MySQL and JPA for ownership and local transactions. No database or security wiring is implemented. Domain models and business APIs are design documents. See [contract](../../Documentation/API-Contracts/farm-plot-service.md), [handbook](../../Documentation/References/01_MS1_Farm_and_Plot_Student_Handbook.md) and [verification](../../Documentation/VERIFICATION.md).
