# MS2 Agro-Environment

Initialized Spring Boot service. Targets Java 17 and retains Spring Boot 4.0.9. Port 8082.

```powershell
mvn -f Backend/agro-environment-service/pom.xml clean verify
mvn -f Backend/agro-environment-service/pom.xml spring-boot:run
```

Run from the repository root on the migration branch. Open http://localhost:8082/hello for `Hello from MS2`, or /actuator/health. Stop the previous process before restarting on the same port.

PROPOSED database environment_db uses MySQL and JPA for ownership and local transactions. No database or security wiring is implemented. Domain models and business APIs are design documents. See [contract](../../Documentation/API-Contracts/agro-environment-service.md), [handbook](../../Documentation/References/02_MS2_Agro_Environment_Student_Handbook.md) and [verification](../../Documentation/VERIFICATION.md).
