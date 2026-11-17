# MS3 Crop Suitability & Seasons

Initialized Spring Boot service. Java 21 and Spring Boot 4.0.9 are retained from the existing project. Port 8083.

```powershell
mvn -f Backend/crop-suitability-service/pom.xml clean verify
mvn -f Backend/crop-suitability-service/pom.xml spring-boot:run
```

Run from the repository root on the migration branch. Open http://localhost:8083/hello for `Hello from MS3`, or /actuator/health. Stop the previous process before restarting on the same port.

PROPOSED database crop_db uses MySQL and JPA for ownership and local transactions. No database or security wiring is implemented. Domain models and business APIs are design documents. See [contract](../../Documentation/API-Contracts/crop-suitability-service.md), [handbook](../../Documentation/References/03_MS3_Crop_Suitability_and_Seasons_Student_Handbook.md) and [verification](../../Documentation/VERIFICATION.md).
