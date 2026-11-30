# Synthetic demonstration inputs

These values are deliberately synthetic fixtures for exercising the screens, arithmetic, and RabbitMQ flow. They are **not** field observations, crop guidance, or irrigation recommendations. Replace them with sourced inputs before interpreting a result outside a software demonstration. AquaWise labels their origin in the provider/source fields and returns the inputs with each estimate.

## Enter through the farmer application

1. Register a local farmer in Keycloak and sign in at `http://localhost:14200`.
2. Create a farm named `DEMO ONLY — Synthetic Farm` and one plot with area `1000 m²`.
3. Set irrigation type to `DEMO ONLY — synthetic` and efficiency to `0.5`.
4. Create crop profile `DEMO ONLY — Synthetic Crop`, with source `DEMO DATA — NOT AGRONOMIC GUIDANCE`. Add one crop stage named `Demo stage` with Kc `1.0`, and plant it on the date used in the estimate.
5. Add seven daily weather snapshots for the estimate's seven dates. Use ET₀ `1.0 mm` and provider `DEMO DATA — SYNTHETIC; NOT A WEATHER OBSERVATION`. The UI records each date; use the same clearly labelled provider text for every row.
6. Request the seven-day estimate. With these inputs, the software should show ETc `1.0 mm/day`, net `1.0 m³/day`, gross `2.0 m³/day`, and gross total `14.0 m³`. These values only illustrate the documented unit conversion and efficiency division.
7. Add a water source with declared volume `20 m³` and record an actual irrigation of `2 m³` for one of the planned days. Check the budget and journal after the RabbitMQ events are consumed.

If events or an estimate are not yet visible, refresh the relevant screen after a few seconds. The event consumers are idempotent, so retrying a delivery does not count the same business event twice.
