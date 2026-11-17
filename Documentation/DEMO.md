# Local initialization demonstration

Run these commands in PowerShell from C:/Users/ghada/webproject/AquaWise_Tunisia on migration/validation1-new-architecture-2026-11-17. This branch contains all six migrated projects. Historical module branches still contain the previous design and have not been updated.

Use JDK 21 and Maven 3.9 or later. Open one terminal per service and keep it running.

| Module | Command from repository root | Browser URL | Response |
| --- | --- | --- | --- |
| MS1 Farm & Plot Management | mvn -f Backend/farm-plot-service/pom.xml spring-boot:run | http://localhost:8081/hello | Hello from MS1 |
| MS2 Agro-Environment | mvn -f Backend/agro-environment-service/pom.xml spring-boot:run | http://localhost:8082/hello | Hello from MS2 |
| MS3 Crop Suitability & Seasons | mvn -f Backend/crop-suitability-service/pom.xml spring-boot:run | http://localhost:8083/hello | Hello from MS3 |
| MS4 Water Demand Estimates | mvn -f Backend/water-demand-service/pom.xml spring-boot:run | http://localhost:8084/hello | Hello from MS4 |
| MS5 Seasonal Water Budget & Supply | mvn -f Backend/water-budget-service/pom.xml spring-boot:run | http://localhost:8085/hello | Hello from MS5 |
| MS6 Irrigation Journal & Analytics | mvn -f Backend/irrigation-journal-service/pom.xml spring-boot:run | http://localhost:8086/hello | Hello from MS6 |

Wait for Started before opening the exact /hello path without a trailing slash. Each hello works independently of Angular, Python and databases. If a port is occupied, inspect the process and stop its own terminal with Ctrl+C before restarting. Never stop every Java process.

With Node.js 24 and npm, run in another terminal:

```powershell
cd Frontend
npm ci
npm start
```

Open http://localhost:4200. The six rows show actual hello replies or OFFLINE. This development proxy is initialization evidence; the proposed protected business flow goes through Gateway later.

The shared Python component currently supports initialization health only. Follow Backend/shared-leaf-screening/README.md to run it on port 8000. It reports modelLoaded false. Pretrained screening and the MS6 inference call remain proposed and should not be demonstrated as working.

For actual migration tests and their temporary ports, see VERIFICATION.md. For the oral running order and source files to open, see SESSION4_DEFENSE_GUIDE.md.
