# MS4 · Water Demand Estimates

Crop water demand with the FAO-56 single crop coefficient method:
`ETc = ET0 × Kc` (mm), `crop use = ETc × area / 1000` (m³), `gross = crop use / efficiency` (m³).

Spring Boot 4.0.9 · Java 17 · Spring Cloud 2025.1.4 · MySQL · RabbitMQ · Keycloak · Eureka name `ms4-water-demand` · port 8084.

## Documentation ([docs/](docs/))

| File | For |
|---|---|
| [01-MS4-ARCHITECTURE](docs/01-MS4-ARCHITECTURE.md), [02-CODE-MAP](docs/02-CODE-MAP.md) | how MS4 works, where each rule is |
| [03-TEAM-STRUCTURE-STANDARD](docs/03-TEAM-STRUCTURE-STANDARD.md) | the package layout every service can follow |
| [04 MS1 Yesmine](docs/04-MS1-CONTRACT.md) · [05 MS2 Ghada](docs/05-MS2-CONTRACT.md) · [06 MS3 Noor](docs/06-MS3-CONTRACT.md) · [07 MS5 Emna](docs/07-MS5-CONTRACT.md) · [08 MS6 Firas](docs/08-MS6-CONTRACT.md) | one integration package per teammate (JSON, codes, tests, message) |
| [09-TEAM-SCENARIO](docs/09-TEAM-SCENARIO.md) | one business flow through all six services, PowerShell script |
| [SHARED-INFRASTRUCTURE-STANDARD](docs/SHARED-INFRASTRUCTURE-STANDARD.md) | the shared Gateway, Eureka, Config, Keycloak, Compose, RabbitMQ rules (send to all) |
| [13-SEASONAL-HISTORY](docs/13-SEASONAL-HISTORY.md) | saved seasonal estimates: rules, examples, codes, comparison |
| [10-DEFENSE-GUIDE](docs/10-DEFENSE-GUIDE.md), [11-EVALUATION-AUDIT](docs/11-EVALUATION-AUDIT.md), [12-INTEGRATION-READINESS-REPORT](docs/12-INTEGRATION-READINESS-REPORT.md) | evaluation preparation and current state |

## API (all need a Keycloak token with role `farmer`)

| Method | Path | Answer |
|---|---|---|
| GET | `/api/v1/water-estimates/preview?et0&kc&areaM2&efficiency` | 200 one day, nothing saved |
| POST | `/api/v1/water-plans` | 201 one-day plan (MS1, optional MS2) |
| POST | `/api/v1/water-estimates/week` | 201 weekly plan, revision 1 (or next revision) |
| GET | `/api/v1/water-estimates/week/{planId}` | 200 latest revision |
| GET | `/api/v1/water-estimates/week?plotId=` | 200 your plans of a plot |
| GET | `/api/v1/water-estimates/week/{planId}/revisions` | 200 all revisions |
| PUT | `/api/v1/water-estimates/week/{planId}` body `{"days":3}` | 200 new revision |
| DELETE | `/api/v1/water-estimates/week/{planId}` | 204 soft delete |
| POST | `/api/v1/water-estimates/season` | 201 season calculated and saved (LOW, TYPICAL, HIGH); 200 already saved |
| GET | `/api/v1/water-estimates/season?plotId=` | 200 your saved seasons of a plot |
| GET | `/api/v1/water-estimates/season/{id}` | 200 inputs and three scenarios |
| GET | `/api/v1/water-estimates/season/compare?first=&second=` | 200 differences of two saved seasons |
| DELETE | `/api/v1/water-estimates/season/{id}` | 204 soft delete |
| POST | `/internal/water-estimates/season` | MS5 only, nothing saved (Gateway refuses `/internal`) |

Public on MS4 (no token): `/hello`, `/actuator/health`, `/v3/api-docs`, `/swagger-ui/index.html`. Through the Gateway only `/ms4/v3/api-docs` and `/ms4/swagger-ui/**` are public.

Swagger through the Gateway:
- Docker: `http://localhost:18080/ms4/swagger-ui/index.html` (expected; Gateway host port 18080)
- Gateway started locally on 8080: `http://localhost:8080/ms4/swagger-ui/index.html` (verified 29 Dec 2026)

Events (exchange `aquawise.events`): `water.plan.created`, `water.plan.revised`, `water.plan.deleted`.

## Run the tests (PowerShell, from the project root)

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
# Optional: put temporary build files on a drive with free space
# $env:TEMP = '<folder with free space>'; $env:TMP = $env:TEMP
.\mvnw.cmd -o -pl Backend/water-demand-service test     # -o: offline, uses ~/.m2 only
```

Expected: 96 tests, 0 failures. No Docker, MySQL, RabbitMQ or Keycloak is needed (H2 + mocks + HTTP mock servers).

## Run with the whole project (Docker)

```powershell
cd Backend
docker compose up -d --build        # needs Docker Desktop; Keycloak uses port 8180: free port 8180 first if another local service uses it
docker compose ps                   # ms4 must be "healthy"
```

## Run MS4 alone from source (no Docker, no MySQL)

```powershell
# 1. Eureka and Gateway (two other terminals)
.\mvnw.cmd -o -pl Backend/eureka-server spring-boot:run
.\mvnw.cmd -o -pl Backend/api-gateway spring-boot:run
# 2. MS4 with the in-memory H2 database of the tests and no RabbitMQ
.\mvnw.cmd -o -pl Backend/water-demand-service spring-boot:run "-Dspring-boot.run.useTestClasspath=true" `
  "-Dspring-boot.run.arguments=--spring.datasource.url=jdbc:h2:mem:ms4local;MODE=MySQL;DB_CLOSE_DELAY=-1 --spring.datasource.username=sa --spring.rabbitmq.host=rabbitmq.invalid --management.health.rabbit.enabled=false"
# 3. Check
curl.exe http://localhost:8761/eureka/apps -H "Accept: application/json"      # MS4-WATER-DEMAND UP
curl.exe -i http://localhost:8080/ms4/v3/api-docs                              # 200 through the Gateway
```

With a local MySQL instead of H2, set `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`,
`SPRING_DATASOURCE_PASSWORD` and `SPRING_JPA_HIBERNATE_DDL_AUTO=update`.

## Get a token (Docker stack running)

```powershell
$realm = Get-Content Documentation\aquawise-realm.json -Raw | ConvertFrom-Json      # demo password read from the shared realm
$pass = ($realm.users | Where-Object username -eq 'farmer').credentials[0].value
$body = @{ client_id='aquawise-postman'; grant_type='password'; username='farmer'; password=$pass }
$TOKEN = (Invoke-RestMethod -Method Post http://localhost:8180/realms/aquawise/protocol/openid-connect/token -Body $body).access_token
Invoke-RestMethod "http://localhost:18080/ms4/api/v1/water-estimates/preview?et0=6&kc=1.15&areaM2=5000&efficiency=0.9" -Headers @{ Authorization = "Bearer $TOKEN" }
```
