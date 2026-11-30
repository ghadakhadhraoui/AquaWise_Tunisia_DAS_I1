# Professor demonstration checklist

## Open these local URLs

- Farmer app: `http://localhost:14200`
- Gateway: `http://localhost:18080`
- Eureka: `http://localhost:18761`
- Config Server example: `http://localhost:18888/farm-plot-service/default`
- Keycloak: `http://localhost:18180` (launch sign-in from the farmer app; do not show credentials or tokens)
- RabbitMQ Management: `http://localhost:15673`
- Swagger UI ports: MS1 `18081`, MS2 `18082`, MS3 `18083`, MS4 `18084`, MS5 `18085`, MS6 `18086` (each `/swagger-ui.html`; JSON at `/v3/api-docs`).

See the detailed order and talk track in [presentation guide](presentation-guide.md), the real Gateway patterns in [API reference](../architecture/api-reference.md), and actual evidence in [test report](../testing/test-report.md).

## Eureka

- Open `http://localhost:18761`.
- Point out the Gateway and six approved MS1–MS6 registrations.
- Explain that registration supports discovery; it does not centralize service data.
- Show the route from Gateway to a service registered by name.

## Gateway

- Open the farmer application at `http://localhost:14200` and sign in.
- Show a browser request going to `http://localhost:18080`, not a service port.
- Explain that no-token requests to all six route families returned 401. Show signed-in Farmer A operations only if the browser session is active.
- Explain Gateway routing, JWT validation, and each service's second owner check.

## Documentation

- Open the API reference and one service's Swagger UI.
- Show endpoints, request validation, and response schemas.
- Walk through the UML and database ownership summary.
- Explain the two RabbitMQ event contracts and each owner's module.

## Main farmer workflow

- Sign in and show the existing Farmer A farm. Avoid adding duplicate demo data or deleting the populated farm.
- Add an irrigation type and efficiency.
- Enter dated, source-labelled environment observations (demo data must be clearly labelled).
- Browse crop profiles and record a planting. Do not claim verified suitability unless a reviewed ruleset exists.
- Add a sourced crop Kc stage and seven dated ET₀ snapshots before requesting a weekly estimate.
- Show MS4's inputs and daily calculation details; verify `water.plan.created` reaches MS5 and MS6.
- Declare supply/storage/deliveries and show the budget's demand, supply, gap and unknown rules.
- Show the already recorded 2.000 m³ irrigation entry; avoid submitting another record. Show the difference and MS5 event receipt if present in the UI.
- Show the optional leaf-screening boundary reports unavailable until a verified model is supplied.

## Verification record (2026-11-30)

- **PASS:** Eureka listed Gateway and all six service instances UP; Config Server returned shared configuration.
- **PASS:** Six OpenAPI JSON endpoints returned 200; Swagger UI endpoints redirected to their pages.
- **PASS:** No-token Gateway requests for MS1–MS6 returned 401.
- **PASS:** Previously verified OpenFeign weekly estimate and both RabbitMQ workflows; preserve and present the existing records.
- **PARTIAL:** Dashboard production build passed, but current browser session is Guest; sign in manually before showing farmer analytics.
- **NOT TESTED:** Farmer B owner-isolation demonstration; do not claim success. Register Farmer B through the app in a separate browser profile after the presentation or if time allows, then test changing Farmer A resource IDs.
- **PARTIAL:** Forced token-expiry refresh. The interceptor fix is present, but do not claim a controlled expiry test.
- **Reminder:** use labelled synthetic values only; no live weather, validated crop suitability, or AI prediction is claimed.
