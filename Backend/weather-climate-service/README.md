# weather-climate-service

Forecasts and observations, rainfall, provenance and freshness.

- Local port `8084`
- Health endpoint `http://localhost:8084/actuator/health`
- Planned private database `mysql_weather`
- [Draft REST contract](../../Documentation/API-Contracts/weather-climate-service.md)

Run `mvn clean verify` and `mvn spring-boot:run` from this directory using JDK 21 and Maven 3.9. The Validation 1 skeleton starts without external services.
