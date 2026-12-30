# API and Gateway

## One entrance

The site calls `/api/...`. Nginx passes it to the Gateway. The Gateway reads the first word, asks Eureka for the service and
removes that word:

```
http://localhost:18080/ms4/api/v1/water-estimates/week   →   ms4-water-demand   /api/v1/water-estimates/week
```

The routes are in `Backend/api-gateway/src/main/resources/application.properties`. For MS4 they are `routes[3]`:
`uri=lb://ms4-water-demand`, `Path=/ms4/**`, `StripPrefix=1`.

| First word | Service | Swagger |
|---|---|---|
| `/ms1` | `ms1-farm-plot` | <http://localhost:18080/ms1/swagger-ui/index.html> |
| `/ms2` | `ms2-agro-environment` | <http://localhost:18080/ms2/swagger-ui/index.html> |
| `/ms3` | `ms3-crop-suitability` | <http://localhost:18080/ms3/swagger-ui/index.html> |
| `/ms4` | `ms4-water-demand` | <http://localhost:18080/ms4/swagger-ui/index.html> |
| `/ms5` | `ms5-water-budget` | <http://localhost:18080/ms5/swagger-ui/index.html> |
| `/ms6` | `ms6-irrigation-journal` | <http://localhost:18080/ms6/swagger-ui/index.html> |
| `/leaf` | `leaf-screening` | only `GET /leaf/health`, for a farmer |

## The token

1. The site sends the user to Keycloak, client `aquawise-angular`, with PKCE. No password passes through our code.
2. Keycloak gives a signed token (JWT). The site sends it in `Authorization: Bearer ...`.
3. The Gateway checks signature, issuer, expiry and the role `farmer` (`GatewaySecurity.java`).
4. The service checks the token again, and then the owner. A service called from inside Docker is protected too.

| Situation | Answer |
|---|---|
| No token, or a changed one | 401 |
| User `viewer`, without the role farmer | 403 |
| Farmer `farmer2` on the plot of `farmer` | 403 |
| `/ms*/internal/**`, `/leaf/screen`, `/leaf/predict-leaf` | 403 for everybody |

### Try it in Swagger

Swagger needs a token. In a terminal (PowerShell), replace PASSWORD by the demo password of `farmer`, which is under "users"
in `Documentation/aquawise-realm.json`:

```powershell
$t = (Invoke-RestMethod -Method Post http://localhost:8180/realms/aquawise/protocol/openid-connect/token -Body @{
  client_id='aquawise-postman'; grant_type='password'; username='farmer'; password='PASSWORD' }).access_token
$t | Set-Clipboard
```

Open Swagger, press **Authorize** and paste. The token is valid for 30 minutes.

## Status codes

| Code | Meaning | Example |
|---|---|---|
| 200, 201, 204 | Read or changed, created, deleted | `POST /week` gives 201 and a `Location` |
| 400 | The request is wrong | eight days in a weekly plan, an irrigation of tomorrow |
| 401, 403 | Not signed in, not allowed | see above |
| 404 | Not found, or deleted | a deleted weekly plan |
| 409 | Conflict with existing data | a second active planting, plots larger than the farm |
| 413, 415 | Photo too large, or not a photo | leaf check |
| 422 | The request is correct but cannot be calculated | `KC_MISSING`, `ET0_MISSING` |
| 503 | Another service or provider does not answer | `CROP_SERVICE_UNAVAILABLE` |

## MS4 endpoints

| Method and path (after `/ms4`) | Does |
|---|---|
| `POST /api/v1/water-estimates/week` | Calculate and save 1 to 7 days. The same planting and first day give a new revision, not a second plan |
| `GET /api/v1/water-estimates/week?plotId=` and `/{planId}` | Latest revisions |
| `GET /api/v1/water-estimates/week/{planId}/revisions` | Every revision |
| `PUT /api/v1/water-estimates/week/{planId}` | Calculate again with another number of days |
| `DELETE /api/v1/water-estimates/week/{planId}` | Soft delete |
| `POST /api/v1/water-plans` | One day, with the forecast ET0 or your own |
| `GET /api/v1/water-estimates/preview` | The formula only, nothing is saved |
| `POST`, `GET /api/v1/water-estimates/season` | Save a season, list the saved ones |
| `GET`, `DELETE /api/v1/water-estimates/season/{id}` | Read, soft delete |
| `GET /api/v1/water-estimates/season/compare?first=&second=` | Compare two |
| `POST /internal/water-estimates/season` | For MS5 only. The Gateway refuses it |

The contracts with JSON examples are in [../API-Contracts](../API-Contracts).
