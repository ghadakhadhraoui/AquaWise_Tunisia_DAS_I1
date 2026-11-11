# farm-field-service

Farm and field registry, locations, areas, water sources and equipment.

- Local port `8082`
- Health endpoint `http://localhost:8082/actuator/health`
- Planned private database `mysql_farms`
- [Draft REST contract](../../Documentation/API-Contracts/farm-field-service.md)

Run `mvn clean verify` and `mvn spring-boot:run` from this directory using JDK 21 and Maven 3.9. The Validation 1 skeleton starts without external services.
