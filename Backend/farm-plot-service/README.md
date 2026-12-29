# MS1 — Farm and Plot Management

## AquaWise Tunisia

MS1 manages agricultural farms and plots, their geographic
coordinates, surface areas and irrigation configuration.

## Features

- Farm creation and retrieval
- Plot creation and retrieval
- Geographic coordinate validation
- Irrigation method, efficiency and flow rate management
- Plot archiving and restoration
- Farm area validation
- Keycloak JWT authentication
- Farmer role authorization and ownership verification
- Interactive Angular and Leaflet frontend

## Technologies

- Java and Spring Boot
- Spring Data JPA and Hibernate
- MySQL
- Spring Security and OAuth2 JWT
- Keycloak
- Eureka Service Discovery
- Spring Cloud OpenFeign
- Swagger / OpenAPI
- Angular and Leaflet
- Docker Compose

## API endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | /api/v1/farms | Create farm |
| GET | /api/v1/farms | List owned farms |
| POST | /api/v1/farms/{farmId}/plots | Create plot |
| GET | /api/v1/farms/{farmId}/plots | List farm plots |
| GET | /api/v1/plots/{plotId} | Retrieve plot |
| PUT | /api/v1/plots/{plotId}/irrigation-setup | Update irrigation |
| PATCH | /api/v1/plots/{plotId}/archived | Archive or restore plot |
| GET | /internal/plots/{plotId}/access | Verify plot ownership |

Internal endpoints are intended for authorized service-to-service
communication and are blocked by the public Gateway.

## Security

The service validates Keycloak JWT tokens and requires the farmer role.
Farm ownership is associated with the authenticated user's subject (sub).

Users cannot access another farmer's private farms or plots.

## Running the project

From the repository root:

    docker compose -f Backend/docker-compose.yml up -d --build

MS1 standalone port: 8081
Shared Gateway port: 18080
Keycloak port: 8180
Frontend port: 4200

My Farm:
http://localhost:4200/my-farm

Swagger:
http://localhost:18080/ms1/swagger-ui/index.html

## Automated tests

From Backend/farm-plot-service:

    mvn test

Verified results on 29 December 2026:

- Tests executed: 61
- Failures: 0
- Errors: 0
- Skipped: 0

## Integration results

The shared six-microservice workflow was tested successfully:

- Farm and plot creation through MS1
- Tomato planting through MS3
- Weather-based weekly irrigation estimation using MS2 and MS4
- RabbitMQ event delivery to MS5 and MS6
- Seven-day irrigation plan with a total gross water demand
  of approximately 107.65 cubic metres

The core creation workflow passed. MS4 plan revision and deletion
endpoints were not exposed in the tested version.

## Frontend integration

The My Farm interface reuses the team's shared Angular design and
integrated Leaflet map. It retrieves real MS1 data, supports farm and
plot creation, irrigation configuration, archiving and restoration.

## Local deployment notes

On Apple Silicon, the shared Alpine Java images required replacement
with compatible standard Java 17 images for the local Docker test.

The complete Docker environment requires sufficient available memory.
Database volumes should be preserved when restarting services.
