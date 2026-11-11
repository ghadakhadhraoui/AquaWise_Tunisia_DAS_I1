# smart-irrigation-service

Estimates, recommendations, resource checks, schedules and task execution state.

- Local port `8085`
- Health endpoint `http://localhost:8085/actuator/health`
- Planned private database `mysql_irrigation`
- [Draft REST contract](../../Documentation/API-Contracts/smart-irrigation-service.md)

Run `mvn clean verify` and `mvn spring-boot:run` from this directory using JDK 21 and Maven 3.9. The Validation 1 skeleton starts without external services.
