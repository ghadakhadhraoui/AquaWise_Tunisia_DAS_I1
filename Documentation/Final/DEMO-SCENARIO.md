# Demonstration, about 12 minutes

Steps 1 to 14 were walked through automatically in a real browser on 30 December 2026.

## Before the professor arrives

1. `.\aquawise start`, then `.\aquawise status`: 14 healthy containers.
2. `.\aquawise monitoring`, if you want to show Grafana.
3. The demonstration farm: on a new PC, `.\aquawise demo-data` (account `farmer`). On the PC of Omar it is in the account **`farmer2`**,
   because `farmer` holds many test farms.
4. Sign in once and open every page once. The first weather and soil answers are slow, the next ones are fast.
5. Open these tabs: the site, Eureka, Swagger of MS4, RabbitMQ (user `aquawise`, password in `Backend/docker-compose.yml`), Grafana.

## The story

A farmer in Kairouan has tomatoes. How much water, is there enough, and what was really applied?

| # | Page | Do | Say | Services |
|---|---|---|---|---|
| 1 | Site, signed out | Open Overview, press Sign in | "Keycloak asks for the password, not us." | Keycloak |
| 2 | Overview | Choose **Tomato plot** | "One line: water planned, basin, weather." | MS1, MS2, MS4, MS5 |
| 3 | My Farm | Show the map and the two plots | "Area and efficiency change every result." | MS1 |
| 4 | Weather & Soil | Read the sources | "Forecast and map, not measurements." | MS2 |
| 5 | Crop Advisor | Tomato, **Check on my plot**, **Check this crop** | "Three explained checks. A warning is not a refusal." | MS3, MS2 |
| 6 | Season & Supply | Show ET₀, Kc and m³ of the week | "ET0 × Kc, then area, then efficiency." | MS4 |
| 7 | same | **Recalculate and save**, confirm, **Revision history** | "The old revision stays." | MS4, MS3, MS1, MS2 |
| 8 | tab Water Supply | Basin and delivery | "MS5 received my plan by RabbitMQ." | MS5 |
| 9 | tab Seasonal Scenarios | **Show the season** | "Ten past years. Not a prediction." | MS5, MS4, MS2 |
| 10 | tab Saved Estimates | Tick both, **Compare two** | "Only shared months are counted, and we say it." | MS4 |
| 11 | Irrigation Journal | Record 5 m³ | "Planned, recorded, difference." | MS6, then RabbitMQ to MS5 |
| 12 | Weather Alerts, Conditions | Show "Heat" | "The farmer chooses the limit." | MS2 |
| 13 | Leaf Check | Photo `tomato-late-blight-westjava.jpg` from `Backend/leaf-screening/tests/images`, tick the experimental option | "The model says early blight, 0.88. The dataset says late blight. A score is not a probability." | MS6, Python |
| 14 | System Monitor | Six services UP | "Measured from the browser." | all |

## Technical proofs

| Show | How |
|---|---|
| Eureka | <http://localhost:8761>: eight names |
| Swagger with a token | [API-AND-GATEWAY.md](API-AND-GATEWAY.md#try-it-in-swagger) |
| 401 | `curl -i http://localhost:18080/ms4/api/v1/water-estimates/week?plotId=00000000-0000-0000-0000-000000000000` |
| 403 | Sign in as `viewer` in a private window |
| RabbitMQ | <http://localhost:15672>, Queues: three queues, each with one consumer |
| Outbox | Below |

### RabbitMQ stops, no plan is lost (2 minutes)

```
docker compose -f Backend/docker-compose.yml stop rabbitmq
```

Recalculate a weekly plan in the site: it is saved. Grafana shows **1** waiting event, or two if you calculate twice.

```
docker compose -f Backend/docker-compose.yml start rabbitmq
```

After about 30 seconds the number is 0 and MS5 has the plan. Leave everything started at the end.

## If something fails

- No internet: weather pages show the saved forecast, or an error message. Show saved estimates, revisions and the journal: they do not need it.
- A page stays empty: press Refresh. If the session has ended (30 minutes), sign in again.
- Keep the screenshots of the rehearsal ready.
