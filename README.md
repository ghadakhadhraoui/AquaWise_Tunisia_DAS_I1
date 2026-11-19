# AquaWise Tunisia

This professor-evaluation submission contains six Spring Boot microservices with public GET /hello endpoints and a Eureka registry. Every Java project targets **Java 17**. No database, Keycloak, Config Server, soil dataset or other business service is required for this demonstration.

MS2 environmental alerts and notifications are **planned design only** in the [updated handbook](Documentation/References/02_MS2_Agro_Environment_Student_Handbook.md) and [class diagram](Documentation/Diagrams/03-agro-environment-service.svg). No alert implementation, database migration or Angular notification interface is included in main. All other business APIs also remain planned.

## Download and start on Windows

Download the main branch ZIP from GitHub and extract it. Open CMD in the extracted folder containing mvnw.cmd and pom.xml. Install a full JDK 17 first. Adjust JAVA_HOME below if your JDK is installed elsewhere. Run each command on its own line.

```cmd
set "JAVA_HOME=C:\Program Files\Java\jdk-17"
set "PATH=%JAVA_HOME%\bin;%PATH%"
mvnw.cmd --version
powershell -NoProfile -ExecutionPolicy Bypass -File .\Start-HelloDemo.ps1 -WithEureka
```

The included Maven Wrapper downloads Maven 3.9.11 on first use; a separate Maven installation is not needed. Internet access is required for the first dependency download. The helper builds all seven projects, then starts the registry and six services. Logs are in ignored .demo/. Allow startup and Eureka registration to finish.

Open http://localhost:8761 for Eureka. Then open these URLs:

| Module | Owner | Project under Backend | URL | Expected response |
| --- | --- | --- | --- | --- |
| MS1 Farm & Plot Management | Yesmine Fattoum | farm-plot-service | http://localhost:8081/hello | Hello from MS1 |
| MS2 Agro-Environment | Ghada Khadhraoui | agro-environment-service | http://localhost:8082/hello | Hello from MS2 |
| MS3 Crop Suitability & Seasons | Noor Al Yaqeen Babay | crop-suitability-service | http://localhost:8083/hello | Hello from MS3 |
| MS4 Water Demand Estimates | Omar Hlal | water-demand-service | http://localhost:8084/hello | Hello from MS4 |
| MS5 Seasonal Water Budget & Supply | Emna Dridi | water-budget-service | http://localhost:8085/hello | Hello from MS5 |
| MS6 Irrigation Journal & Analytics | Firas Hassine | irrigation-journal-service | http://localhost:8086/hello | Hello from MS6 |

Professor: Badi3a (Badia Bouhdid).

localhost refers to the professor's own computer. Downloading the repository alone does not run the services. The terminal/helper must start them first.

Stop only the helper's recorded processes with:

```cmd
powershell -NoProfile -ExecutionPolicy Bypass -File .\Stop-HelloDemo.ps1
```

## Start each application separately

Instead of the helper, start Eureka in one CMD terminal from the repository root:

```cmd
mvnw.cmd -f Infrastructure/eureka-server/pom.xml spring-boot:run
```

Then run one service command in each separate terminal. Set JAVA_HOME/PATH in each new terminal if needed, and stay in the repository root.

```cmd
mvnw.cmd -f Backend/farm-plot-service/pom.xml spring-boot:run
mvnw.cmd -f Backend/agro-environment-service/pom.xml spring-boot:run
mvnw.cmd -f Backend/crop-suitability-service/pom.xml spring-boot:run
mvnw.cmd -f Backend/water-demand-service/pom.xml spring-boot:run
mvnw.cmd -f Backend/water-budget-service/pom.xml spring-boot:run
mvnw.cmd -f Backend/irrigation-journal-service/pom.xml spring-boot:run
```

Wait for Started ...Application, open the matching URL, and keep that terminal open. Ctrl+C stops its service. To run a service without discovery, append "-Dspring-boot.run.profiles=hello-demo". The helper enables discovery again when -WithEureka is selected.

## Build and common errors

```cmd
mvnw.cmd clean verify
```

This builds six services and Eureka and runs the existing application health tests. Stop running jars before clean on Windows to avoid locked target files. [Verification](Documentation/VERIFICATION.md) records the fresh-download test results.

| Problem | Solution |
| --- | --- |
| mvn is not recognized | Use included mvnw.cmd from the extracted project root |
| POM does not exist / not a Git repository | Change to the project folder; the ZIP does not need Git to run |
| Invalid target release 17 | Select a full JDK 17 or newer and check JAVA_HOME |
| Port already in use | Stop the earlier instance with Ctrl+C or the stop helper; never kill all Java processes |
| Cannot delete target jar | Stop the instance using that jar before rebuilding |
| Eureka shows fewer services initially | Allow registration/cache time and refresh after services finish starting |
| VS Code Oracle extension requires Java 21 | Its language-server runtime is separate from the application's Java 17 target |

The existing Angular status client is retained unchanged but is unnecessary for the six direct Hello demonstrations. No new notification UI is included. Existing [architecture and UML](Documentation/Diagrams/README.md), [API designs](Documentation/API-Contracts/README.md), [technical report](Documentation/Technical-Document/Validation-1.pdf) and [team plan](Documentation/TEAM-PLAN.md) are retained. These describe planned business functionality, not implemented endpoints. The presentation is managed externally and is unchanged.
