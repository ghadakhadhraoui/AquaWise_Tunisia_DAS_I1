# Proposed shared infrastructure

Eureka discovery is now initialized under [eureka-server](eureka-server/README.md), with clients in all six Spring Boot services. Spring Cloud Gateway, Config Server, Keycloak, RabbitMQ and Docker Compose remain proposed. The hello demo can run independently with Eureka disabled as documented in the registry README.

Each Spring Boot service will own one MySQL database and restricted credentials: farm_db, environment_db, crop_db, water_estimate_db, supply_db and journal_db. A single MySQL instance with isolated databases is proposed, subject to professor acceptance. Keycloak requires separate platform storage. The proposed Python service is stateless; its advanced-database requirement remains unresolved.

Use explicit Gateway routes from Documentation/API-Contracts/README.md. Never enable automatic discovery routes that expose internal endpoints. Services validate JWTs and use MS1 for owner checks. Java callers forward user JWTs; MS6 sends only image and cropCode to private Python. Keep databases, RabbitMQ and Python private. Docker Compose starts components; it is a deployment boundary rather than a request-processing service.

Keep credentials in local environment variables and out of Git. Spring Cloud 2025.1.4 is paired with the existing Boot 4.0.9 for Eureka. Future Swagger and other platform versions still need workshop alignment. No Docker startup, database, Keycloak or RabbitMQ test is claimed here. Eureka verification is recorded separately in Documentation/VERIFICATION.md.
