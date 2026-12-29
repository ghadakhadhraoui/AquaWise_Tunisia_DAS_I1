# AquaWise — Shared Infrastructure Standard (for all six services)

**For:** Yesmine (MS1), Ghada (MS2), Noor (MS3), Omar (MS4), Emna (MS5), Firas (MS6).
**Written from:** the real files at commit 29bcdae. **Status:** proposal from MS4; nothing in the shared files was
changed. Shared responsibilities in `Documentation/TEAM-PLAN.md`: Keycloak and Gateway security review (Yesmine),
Eureka and Config design (Noor), Docker design (Firas).

**One rule:** there is **one** infrastructure for the whole project. Nobody creates a second Gateway, Eureka, Config
Server, Keycloak realm, broker, database server, Dockerfile or compose file for their own service. A change to a shared
file is proposed to the team first (section 10), then made once, by one person, in one commit.

## 1. Shared components and their files

| Component | Exact path | What it does |
|---|---|---|
| API Gateway | `Backend/api-gateway/` (`src/main/resources/application.properties`, `GatewaySecurity.java`) | one entry point `http://localhost:18080`, routes `/msN/**`, checks the token |
| Eureka | `Backend/eureka-server/` | service registry, `http://localhost:8761` |
| Config Server | `Backend/config-server/` (`src/main/resources/shared/*.properties`) | shared settings, `native` profile, port 8888 |
| Keycloak realm | `Documentation/aquawise-realm.json` | realm `aquawise`, clients, roles, demo users |
| Docker Compose | `Backend/docker-compose.yml` | the whole stack (project name `aquawise-cp2`) |
| Dockerfile | `Backend/Dockerfile` | one multi-stage build for every Java module (`--build-arg MODULE=<folder>`) |
| Databases | `Backend/init.sql` | one MySQL 8.4 server, one database + one user per service |
| Broker | service `rabbitmq` in the compose file | RabbitMQ 4.1, exchange `aquawise.events` |
| Front end | `Frontend/` (`nginx.conf`, `proxy.conf.json`) | Angular; `/api/**` → Gateway (`/api/ms4/...` → `/ms4/...`) |
| Root build | `pom.xml` (root) | lists the nine Maven modules |
| Shared contracts | `Documentation/API-Contracts/*.md` | endpoint and event contracts of every service |

## 2. Service names and ports

| Service | Folder (`MODULE`) | `spring.application.name` = Eureka name | Port | Gateway prefix | Database / user | Host port |
|---|---|---|---|---|---|---|
| Gateway | `api-gateway` | `api-gateway` | 8080 | — | — | **18080** |
| Eureka | `eureka-server` | — | 8761 | — | — | 8761 |
| Config | `config-server` | `config-server` | 8888 | — | — | none |
| Keycloak | image 26.3.3 | — | 8080 | — | own volume | **8180** |
| RabbitMQ | image 4.1.3 | — | 5672 | — | own volume | 15672 (UI) |
| MySQL | image 8.4.4 | — | 3306 | — | — | none |
| MS1 | `farm-plot-service` | `ms1-farm-plot` | 8081 | `/ms1` | `farm_db` / `farm` | none |
| MS2 | `agro-environment-service` | `ms2-agro-environment` | 8082 | `/ms2` | `environment_db` / `environment` | none |
| MS3 | `crop-suitability-service` | `ms3-crop-suitability` | 8083 | `/ms3` | `crop_db` / `crop` | none |
| MS4 | `water-demand-service` | `ms4-water-demand` | 8084 | `/ms4` | `water_estimate_db` / `water_estimate` | none |
| MS5 | `water-budget-service` | `ms5-water-budget` | 8085 | `/ms5` | `supply_db` / `supply` | none |
| MS6 | `irrigation-journal-service` | `ms6-irrigation-journal` | 8086 | `/ms6` | `journal_db` / `journal` | none |
| Leaf screening | `leaf-screening` (Python) | `leaf-screening` | 8000 | `/leaf` | — | none |
| Front end | `Frontend` | — | 80 | — | — | 4200 |

Versions: **Java 17** everywhere (the Dockerfile uses `eclipse-temurin-17`). Spring Boot 4.0.9 + Spring Cloud 2025.1.4
in seven modules; `api-gateway` and `farm-plot-service` use 4.0.10 + 2025.1.5 (patch difference, compatible).

## 3. Configuration inside each service (the only files you own)

`src/main/resources/application.properties` — same keys in every service, local defaults after the `:`:

```properties
spring.application.name=msN-name
server.port=808N
eureka.client.serviceUrl.defaultZone=${EUREKA_SERVER_URL:http://localhost:8761/eureka/}
eureka.instance.prefer-ip-address=true
spring.security.oauth2.resourceserver.jwt.issuer-uri=${KEYCLOAK_ISSUER_URI:http://localhost:8180/realms/aquawise}
spring.security.oauth2.resourceserver.jwt.jwk-set-uri=${KEYCLOAK_JWK_SET_URI:http://localhost:8180/realms/aquawise/protocol/openid-connect/certs}
management.endpoints.web.exposure.include=health
# Swagger and redirects use the /msN prefix sent by the Gateway (X-Forwarded-Prefix)
server.forward-headers-strategy=framework
spring.cloud.config.import-check.enabled=false
```

`src/main/resources/application-docker.properties` (profile `docker`, set by compose):

```properties
spring.config.import=optional:configserver:${CONFIG_SERVER_URL:http://config:8888}
```

`src/main/resources/application-hello-demo.properties`: `eureka.client.enabled=false` (start alone).

Shared values for your service go in **`Backend/config-server/src/main/resources/shared/<spring.application.name>.properties`**
(team-reviewed, never a password). `shared/application.properties` applies to everyone (Feign: connect 2 s, read 5 s).
Values from the Config Server win over your own `application.properties`.

Never put in your service: a Gateway route, a Eureka server, a realm file, a broker, a second Dockerfile or compose file.

## 4. Gateway routing conventions

Every business service has exactly this route in `Backend/api-gateway/src/main/resources/application.properties`
(MS4 shown; index `[3]`):

```properties
spring.cloud.gateway.server.webflux.routes[3].id=ms4-water-demand
spring.cloud.gateway.server.webflux.routes[3].uri=lb://ms4-water-demand
spring.cloud.gateway.server.webflux.routes[3].predicates[0]=Path=/ms4/**
spring.cloud.gateway.server.webflux.routes[3].filters[0]=StripPrefix=1
spring.cloud.gateway.server.webflux.routes[3].filters[1]=SetRequestHeader=X-Forwarded-Prefix, /ms4
spring.cloud.gateway.server.webflux.routes[3].filters[2]=PreserveHostHeader
```

Rules (from `GatewaySecurity.java`):

| Path at the Gateway | Rule |
|---|---|
| `/actuator/health`, `/msN/swagger-ui/**`, `/msN/swagger-ui.html`, `/msN/v3/api-docs/**` | public |
| `/msN/internal/**` | **always refused (403)**: service-to-service only, inside the Docker network |
| everything else | token with realm role `farmer` |

Consequences for your service:
- Public paths: `/api/v1/...` (through the Gateway). Paths for other services only: `/internal/...` (never through the Gateway).
- Your Swagger page through the Gateway: `http://localhost:18080/msN/swagger-ui/index.html`.
- Services call each other **by Eureka name with OpenFeign** (`@FeignClient(name = "ms1-farm-plot")`), never through
  the Gateway and never with a fixed URL.

## 5. Keycloak conventions

| Item | Value |
|---|---|
| Realm | `aquawise` (file `Documentation/aquawise-realm.json`, imported at start) |
| Clients | `aquawise-angular` (front end, PKCE), `aquawise-postman` (tests, password grant) |
| Realm roles | `farmer` (can use the API), `viewer` (no API access) |
| Demo users | `farmer`, `farmer2` (role `farmer`), `viewer` (role `viewer`); passwords in the realm file |
| Issuer (`iss`) | `http://localhost:8180/realms/aquawise` (`KC_HOSTNAME`) — same value in every service |
| Keys inside Docker | `http://keycloak:8080/realms/aquawise/protocol/openid-connect/certs` (`KEYCLOAK_JWK_SET_URI`) |
| Audience | both clients add `ms1-farm-plot` (MS1 checks it). Any other audience = a realm change for the team |
| Roles in the token | claim `realm_access.roles` → map to `ROLE_farmer` in your `SecurityFilterChain` |
| Owner of data | always the token `sub` (`jwt.getSubject()` / `Principal.getName()`), never a header or body field |
| Service to service | forward the user's `Authorization` header in Feign; no service account exists |

Recommended in each service: public = `/hello`, `/actuator/health`, Swagger; everything else `hasRole("farmer")`,
including `/internal/**` (the Gateway does not protect internal calls).

Get a token (PowerShell, from the repository root):

```powershell
$realm = Get-Content Documentation\aquawise-realm.json -Raw | ConvertFrom-Json
$pass = ($realm.users | Where-Object username -eq 'farmer').credentials[0].value
$TOKEN = (Invoke-RestMethod -Method Post http://localhost:8180/realms/aquawise/protocol/openid-connect/token `
  -Body @{ client_id = 'aquawise-postman'; grant_type = 'password'; username = 'farmer'; password = $pass }).access_token
```

## 6. Docker Compose conventions (`Backend/docker-compose.yml`)

Every Java service block looks like this (MS4 shown):

```yaml
  ms4:
    <<: *java                                  # restart policy + healthcheck on /actuator/health
    build:
      context: ..
      dockerfile: Backend/Dockerfile           # the one shared Dockerfile
      args: { MODULE: water-demand-service }
    environment:
      <<: [*runtime, *broker]                  # *broker only if the service uses RabbitMQ
      SERVER_PORT: 8084
      SPRING_DATASOURCE_URL: jdbc:mysql://mysql:3306/water_estimate_db?allowPublicKeyRetrieval=true&useSSL=false&serverTimezone=UTC
      SPRING_DATASOURCE_USERNAME: water_estimate
      SPRING_DATASOURCE_PASSWORD: <database password>   # placeholder here; the real value is set in Backend/docker-compose.yml
    depends_on:
      eureka:   { condition: service_healthy }
      config:   { condition: service_healthy }
      keycloak: { condition: service_healthy }
      mysql:    { condition: service_healthy }
      rabbitmq: { condition: service_healthy }
      ms6:      { condition: service_healthy }  # consumers start before producers (see section 7)
```

- `*runtime` sets `EUREKA_SERVER_URL`, `SPRING_PROFILES_ACTIVE=docker`, `SPRING_JPA_HIBERNATE_DDL_AUTO=update`,
  `KEYCLOAK_ISSUER_URI`, `KEYCLOAK_JWK_SET_URI` and small JVM memory limits. Do not repeat them per service.
- `*broker` sets `SPRING_RABBITMQ_HOST=rabbitmq` and the broker user.
- Business services publish **no host port**: they are reached through the Gateway only.
- `/actuator/health` must stay public in your service: the compose healthcheck and the start order depend on it.
- Start order: MySQL, RabbitMQ, Keycloak → Eureka, Config → Gateway → MS1, MS2, MS3 → MS5 → MS6 → MS4 → front end.
- A new database = 3 lines in `Backend/init.sql` (only runs on an **empty** MySQL volume; never delete the volume
  of a teammate to re-run it).

## 7. RabbitMQ conventions

| Item | Rule |
|---|---|
| Exchange | one topic exchange `aquawise.events`, durable, declared by every user of the broker |
| Routing key | `domain.thing.verb`: `water.plan.created`, `water.plan.revised`, `water.plan.deleted`, `irrigation.recorded`, `irrigation.deleted` |
| Queue | declared by the **consumer**: `<consumer>.<topic>` (`ms5.water-plan`, `ms6.water-plan`, `ms5.irrigation`), durable |
| Message | JSON with `eventId`, `eventType`, `schemaVersion` (1), `occurredAt` (UTC), `producer` + business fields |
| Producer | save the event in an outbox table in the same transaction, send after commit, retry (MS4 and MS6 do this) |
| Consumer | drop a known `eventId`; never let an older version replace a newer one; reject unreadable messages without requeue |
| Order | a message sent before its queue exists is lost → consumers start first (compose `depends_on`) |

## 8. What each student configures, and what stays shared

| Inside **your** service (you decide) | **Shared** (team decision, one commit) |
|---|---|
| controllers, services, entities, repositories, DTOs | Gateway routes and security |
| your `application*.properties` (keys of section 3) | Eureka and Config Server code |
| your `SecurityFilterChain` and role converter | `shared/*.properties` in the Config Server |
| your Feign clients and their timeouts (`contextId`) | realm file (clients, roles, users, audiences) |
| your queues, bindings, listeners, outbox | exchange name, routing key names, event envelope |
| your tests and your `docs/` | `docker-compose.yml`, `Dockerfile`, `init.sql`, root `pom.xml` |
| your Swagger annotations | `Documentation/API-Contracts/*.md` (contract changes are agreed with the consumer) |

## 9. Compatibility check before merging (each student, on their branch)

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
.\mvnw.cmd -pl Backend/<your-folder> test                                    # 1. your tests pass on Java 17
git diff --stat origin/main -- Backend/api-gateway Backend/eureka-server Backend/config-server `
    Backend/docker-compose.yml Backend/Dockerfile Backend/init.sql Documentation/aquawise-realm.json pom.xml  # 2. empty, or approved
cd Backend; docker compose up -d --build; docker compose ps                   # 3. every service "healthy"
Invoke-RestMethod http://localhost:8761/eureka/apps -Headers @{ Accept = 'application/json' } |
    ForEach-Object { $_.applications.application.name }                       # 4. your Eureka name is listed
curl.exe -s -o NUL -w "%{http_code}`n" http://localhost:18080/msN/v3/api-docs  # 5. 200 (Swagger through the Gateway)
curl.exe -s -o NUL -w "%{http_code}`n" http://localhost:18080/msN/api/v1/...   # 6. 401 without token
# 7. with $TOKEN (section 5): 200; with the viewer token: 403
# 8. run docs/09-TEAM-SCENARIO.md of MS4 (whole business flow, all six services)
```

## 10. Current state: deviations found at commit 29bcdae (read in the code, not run)

| # | Where | Observation | Blocking? | Proposal |
|---|---|---|---|---|
| 1 | MS2, MS3, MS5 security | accept any valid token (`authenticated()`), no `farmer` role check; MS1, MS4, MS6 check the role | no (Gateway checks the role on public paths) | add `hasRole("farmer")` + realm role converter (owner's choice) |
| 2 | `api-gateway`, `farm-plot-service` POMs | Boot 4.0.10 / Cloud 2025.1.5, others 4.0.9 / 2025.1.4 | no | align at the next shared commit |
| 3 | `Backend/irrigation-journal-service/Dockerfile` | second Dockerfile, not used by compose (compose uses `Backend/Dockerfile`) | no | delete or keep for local use (MS6 owner) |
| 4 | `Documentation/API-Contracts/water-demand-service.md`, `events.md` | still say "PROPOSED, not in a repository"; no PUT/DELETE/revisions, no `water.plan.deleted`; `events.md` names queue `ms5.irrigation-recorded`, the code uses `ms5.irrigation` | no | update the docs (proposed rows in [12-INTEGRATION-READINESS-REPORT.md](12-INTEGRATION-READINESS-REPORT.md)) |
| 5 | `water.plan.deleted` | published by MS4, not bound by MS5/MS6 | no (message dropped) | MS5, MS6 bind it ([07](07-MS5-CONTRACT.md), [08](08-MS6-CONTRACT.md)) |
| 6 | MS2 real forecast | only today → today + 15 days; demo with fixed dates needs `MS2_WEATHER_DEMO=true` | no | optional line in compose `ms2.environment`: `MS2_WEATHER_DEMO: ${MS2_WEATHER_DEMO:-false}` |
| 7 | MS4 computer | port 8180 used by another local service; Docker not installed | blocks the local run only | free port 8180 (`Get-NetTCPConnection -LocalPort 8180`) before `docker compose up` |

**MS4 itself:** uses only the shared components above; it has no own Dockerfile, compose file, Gateway, realm or
broker. Its route, database, compose block and Config Server file (`shared/ms4-water-demand.properties`) already
exist. **No shared change is required for MS4.** The only MS4-specific value outside MS4 is
`ms4.outbox.every=PT20S` in the Config Server, already present.
