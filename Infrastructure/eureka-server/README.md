# AquaWise Eureka registry

Requires JDK 17 and Maven 3.9 or later. From the repository root, start the registry first:

```cmd
mvn -f Infrastructure/eureka-server/pom.xml spring-boot:run
```

Open http://localhost:8761. Keep its terminal open, then start each Spring Boot service in a separate terminal using its existing command. The six services register using their existing spring.application.name values. Ports 8081-8086 and GET /hello are unchanged. Restart any service that was running before these dependency changes. Registration may take a short time to appear.

EUREKA_SERVER_URL optionally overrides the client registry URL. This is a local unauthenticated demonstration. Gateway, authentication and business functionality are outside this change.

For an independent hello demo without discovery, append the following option to the service's Maven command:

```cmd
"-Dspring-boot.run.arguments=--eureka.client.enabled=false"
```

Existing application tests disable discovery to keep their health assertions independent of a running registry. The registration smoke test is recorded in Documentation/VERIFICATION.md.

Versions follow the [Spring Cloud 2025.1.4 release](https://spring.io/blog/2026/10/23/spring-cloud-2025-1-4-has-been-released/) and [Eureka documentation](https://docs.spring.io/spring-cloud-netflix/reference/spring-cloud-netflix.html).
