# ms2-crop-soil-service

Crops, planting seasons, growth stages, soil and crop water parameters.

- Local port `8083`
- Health endpoint `http://localhost:8083/actuator/health`
- Planned private database `mysql_cropsoil`
- [Draft REST contract](../../Documentation/API-Contracts/ms2-crop-soil-service.md)

Run `mvn clean verify` and `mvn spring-boot:run` from this directory using JDK 21 and Maven 3.9. The Validation 1 skeleton starts without external services.
