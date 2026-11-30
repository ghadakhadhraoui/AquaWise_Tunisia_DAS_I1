FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY . .
ARG MODULE
RUN --mount=type=cache,target=/root/.m2 mvn -B -pl "${MODULE}" -am package
RUN mkdir -p /out && find "${MODULE}/target" -maxdepth 1 -name '*.jar' ! -name 'original-*' -exec cp {} /out/app.jar \;
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /out/app.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java","-XX:MaxRAMPercentage=75.0","-jar","/app/app.jar"]
