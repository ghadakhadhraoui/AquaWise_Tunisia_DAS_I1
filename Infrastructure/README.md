# Proposed shared infrastructure

Spring Cloud Gateway, Eureka, Config Server, Keycloak, RabbitMQ and Docker Compose are proposed platform components. No running integration infrastructure or Compose configuration is included in this migration. The existing hello demo runs without them.

Each Spring Boot service will own one MySQL database and restricted credentials: farm_db, environment_db, crop_db, water_estimate_db, supply_db and journal_db. A single MySQL instance with isolated databases is proposed, subject to professor acceptance. Keycloak requires separate platform storage. The proposed Python service is stateless; its advanced-database requirement remains unresolved.

Use explicit Gateway routes from Documentation/API-Contracts/README.md. Never enable automatic discovery routes that expose internal endpoints. Services validate JWTs and use MS1 for owner checks. Java callers forward user JWTs; MS6 sends only image and cropCode to private Python. Keep databases, RabbitMQ and Python private. Docker Compose starts components; it is a deployment boundary rather than a request-processing service.

Keep credentials in local environment variables and out of Git. Choose Spring Cloud and Swagger versions only after workshop alignment. No compatibility, Docker startup, database, Keycloak or RabbitMQ test is claimed here.
