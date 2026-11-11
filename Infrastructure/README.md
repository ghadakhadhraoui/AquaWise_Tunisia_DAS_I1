# Integration infrastructure

The planned Compose environment includes Spring Cloud Gateway, Eureka Discovery, Spring Cloud Config, Keycloak, MySQL, MongoDB and RabbitMQ. The six business applications run independently for Validation 1. Gateway, discovery and config are platform components.

Use one logical MySQL database and restricted credentials per owner for User & Access and MS2–MS5. Use a separate MongoDB database for MS6. Give Keycloak separate infrastructure storage. Do not share service data through database reads. Expose public API routes through the gateway and keep internal routes and data stores on the integration network.

Plan health checks, persisted volumes and environment-managed credentials when Compose is implemented. See the [architecture diagram](../Documentation/Diagrams/01-architecture.mmd) and [interaction inventory](../Documentation/API-Contracts/README.md).

The six final modules and existing project-folder mapping are defined in the [root README](../README.md). MS1 – User & Access Management (NEW) is the first module. There are six business services. Platform components are infrastructure.
