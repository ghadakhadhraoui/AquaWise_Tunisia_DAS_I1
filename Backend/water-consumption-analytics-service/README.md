# water-consumption-analytics-service

Actual consumption, planned-versus-actual summaries and cost reporting.

- Local port `8086`
- Health endpoint `http://localhost:8086/actuator/health`
- Planned private database `mongo_analytics`
- [Draft REST contract](../../Documentation/API-Contracts/water-consumption-analytics-service.md)

Run `mvn clean verify` and `mvn spring-boot:run` from this directory using JDK 21 and Maven 3.9. The Validation 1 skeleton starts without external services.
