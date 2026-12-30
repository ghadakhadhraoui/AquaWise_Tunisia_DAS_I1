# AquaWise Tunisia: final documentation

AquaWise tells a farmer how much water a crop needs, until when the water supply is enough, and what was really applied.
Six Spring Boot services, one Python service and an Angular site run together in Docker.

**Start:** `.\aquawise start` in the project folder, then <http://localhost:4200>. Details in [SECOND-PC-SETUP.md](SECOND-PC-SETUP.md).

| Read | To learn |
|---|---|
| [ARCHITECTURE.md](ARCHITECTURE.md) | The parts, their databases and why they are separate |
| [API-AND-GATEWAY.md](API-AND-GATEWAY.md) | Addresses, Swagger, tokens and status codes |
| [COMMUNICATION-FLOWS.md](COMMUNICATION-FLOWS.md) | OpenFeign calls, RabbitMQ events, and what happens when a service stops |
| [REAL-DATA-SOURCES.md](REAL-DATA-SOURCES.md) | Where every number comes from, and what is only an estimate |
| [DEMO-SCENARIO.md](DEMO-SCENARIO.md) | A 12-minute demonstration, step by step |
| [MS4-DEFENSE-GUIDE.md](MS4-DEFENSE-GUIDE.md) | MS4 explained in simple English, questions and code changes |
| [CHECKPOINT-2-AUDIT.md](CHECKPOINT-2-AUDIT.md) | The 11 criteria: evidence, how to show it, what is missing |
| [TEST-RESULTS.md](TEST-RESULTS.md) | What was tested, when, and which tests use mocks |

Documentation kept where it belongs: API contracts in [../API-Contracts](../API-Contracts), MS4 in detail in
[water-demand-service/docs](../../Backend/water-demand-service/docs), the leaf model in
[RESULTS.md](../../Backend/leaf-screening/RESULTS.md), diagrams in [../Diagrams](../Diagrams).
The handbooks in [../References](../References) are the first proposals of the team. They describe the design, not always the final code.
