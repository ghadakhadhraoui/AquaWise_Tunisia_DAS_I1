# common-user-service

Profiles, farm memberships, worker permissions and assignments. Keycloak owns credentials and tokens.

- Local port `8081`
- Health endpoint `http://localhost:8081/actuator/health`
- Planned private database `mysql_users`
- [Draft REST contract](../../Documentation/API-Contracts/common-user-service.md)

Run `mvn clean verify` and `mvn spring-boot:run` from this directory using JDK 21 and Maven 3.9. The Validation 1 skeleton starts without external services.
