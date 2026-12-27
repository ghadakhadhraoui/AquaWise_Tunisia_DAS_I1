# MS6 - shared infrastructure handoff

MS6 owns this module only. The Gateway, realm, Compose and other microservices remain with their owners. This guide is a proposed configuration, not a replacement for their files.

## Service discovery and routes

Default names remain `ms6-irrigation-journal` and `ms1-farm-plot` (original MS6 contract). For Nour's proposed infrastructure, set `MS6_SERVICE_NAME=irrigation-journal-service` and `MS1_SERVICE_NAME=farm-plot-service` if MS1 actually registers that name. Check Eureka first. MS1 must expose `GET /internal/plots/{plotId}/access` with the user's JWT; it must return plotId, farmId, ownerSub and allowed. Do not expose the internal route through Gateway.

Gateway owner: include both `/api/v1/irrigation-records`, `/api/v1/irrigation-records/**` and `/api/v1/irrigation-analytics` in the MS6 route predicates, using the actual Eureka name in `lb://`. Do not replace unrelated predicates. MS6 does not currently implement leaf-checks, plan-days or differences endpoints. For Swagger, expose MS6 OpenAPI/UI through a service-specific path or the agreed shared Swagger setup, without shadowing other services' documentation. Preserve bearer authentication on business endpoints.

## Compose settings for the infrastructure owner

If building from the root of the current team layout, MS6 build context is `./Backend/irrigation-journal-service` and Dockerfile is `Dockerfile`. Resolve the context relative to the actual Compose file. Nour's `implementation/backend` layout is different. Do not copy or replace the entire Compose file.

Suggested settings for MS6 in Nour's proposed Compose (keep existing settings for other services):

```yaml
MS6_SERVICE_NAME: irrigation-journal-service
MS1_SERVICE_NAME: farm-plot-service
SERVER_PORT: 8086
DB_URL: jdbc:mysql://mysql:3306/journal_db?useSSL=false&allowPublicKeyRetrieval=true
DB_USER: ${JOURNAL_DB_USER:?Set JOURNAL_DB_USER in .env}
DB_PASSWORD: ${JOURNAL_DB_PASSWORD:?Set JOURNAL_DB_PASSWORD in .env}
EUREKA_URL: http://eureka-server:8761/eureka/
KEYCLOAK_ISSUER_URI: http://localhost:${KEYCLOAK_HOST_PORT:-18180}/realms/aquawise
KEYCLOAK_JWK_SET_URI: http://keycloak:8080/realms/aquawise/protocol/openid-connect/certs
RABBITMQ_HOST: rabbitmq
RABBITMQ_PORT: 5672
RABBITMQ_USER: ${RABBITMQ_USER:?Set RABBITMQ_USER in .env}
RABBITMQ_PASSWORD: ${RABBITMQ_PASSWORD:?Set RABBITMQ_PASSWORD in .env}
```

Set `JOURNAL_FARMER_ROLE` to the exact farmer realm role if it differs from `farmer`. Never enable the `test` profile in deployment. No real secrets belong in Git. Check that the journal database and user exist, the broker is healthy, and the healthcheck command is available in the runtime image. The current MS6 does not require leaf-screening to start.

## Verify with the team

- Eureka: confirm actual MS1 and MS6 registered service names.
- Gateway: call analytics and CRUD using an authorized farmer JWT; missing token -> 401, wrong role/owner -> 403. Unavailable MS1 -> 503.
- RabbitMQ: exchange `aquawise.events`, MS6 queue `ms6.water-plan`, routing keys `water.plan.created`, `water.plan.revised`, outgoing `irrigation.recorded`. Confirm MS4 and MS5 use the same event schema.
- Docker: check health and persistence of journal_db; verify all services start together.
- Maven test profile uses H2 and isolates external infrastructure. Passing it is not proof of live integration. RabbitMQ publish recovery and optional leaf screening remain incomplete.
