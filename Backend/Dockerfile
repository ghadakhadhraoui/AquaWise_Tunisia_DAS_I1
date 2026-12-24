FROM maven:3.9-eclipse-temurin-17-alpine AS build
WORKDIR /src
COPY pom.xml .
COPY Backend Backend
RUN if [ -s Backend/local-build-ca.crt ]; then keytool -importcert -noprompt -cacerts -storepass changeit -alias local-build -file Backend/local-build-ca.crt; fi
RUN --mount=type=cache,target=/root/.m2 mvn -U -B -ntp -Dmaven.test.skip=true package
FROM eclipse-temurin:17-jre-alpine
ARG MODULE
COPY --from=build /src/Backend/${MODULE}/target/*.jar /app.jar
ENTRYPOINT ["java","-jar","/app.jar"]
