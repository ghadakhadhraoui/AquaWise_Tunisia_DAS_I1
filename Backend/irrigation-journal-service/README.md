# MS6 Irrigation Journal & Analytics

Initialized Spring Boot service. Java 21 and Spring Boot 4.0.9 are retained from the existing project. Port 8086.

```powershell
mvn -f Backend/irrigation-journal-service/pom.xml clean verify
mvn -f Backend/irrigation-journal-service/pom.xml spring-boot:run
```

Run from the repository root on the migration branch. Open http://localhost:8086/hello for `Hello from MS6`, or /actuator/health. Stop the previous process before restarting on the same port.

PROPOSED database journal_db uses MySQL and JPA for ownership and local transactions. No database or security wiring is implemented. Domain models and business APIs are design documents. See [contract](../../Documentation/API-Contracts/irrigation-journal-service.md), [handbook](../../Documentation/References/06_MS6_Irrigation_Journal_and_Analytics_Student_Handbook.md) and [verification](../../Documentation/VERIFICATION.md).
