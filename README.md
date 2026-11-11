# AquaWise Tunisia

AquaWise Tunisia is a student project for managing farm irrigation. The proposed system helps farm teams plan watering and compare measured water use with approved schedules.

The Session 4 demo includes six Spring Boot services, an Angular dashboard, and a Python weather endpoint. Each Spring Boot service exposes a standalone `GET /hello` endpoint. The weather service also calls FastAPI over HTTP using sample weather data. The [technical report](Documentation/Technical-Document/Validation-1.md) describes the planned irrigation and water-use features.

## Services

Each service has its own Git branch. The branch name matches the directory name under `Backend/`.

| Module | Branch and directory name | Demo endpoint |
| --- | --- | --- |
| MS1 — User & Access Management | `user-access-service` | [localhost:8081/hello](http://localhost:8081/hello) |
| MS2 — Farm & Field Management | `farm-field-service` | [localhost:8082/hello](http://localhost:8082/hello) |
| MS3 — Crop & Soil Management | `crop-soil-service` | [localhost:8083/hello](http://localhost:8083/hello) |
| MS4 — Weather & Climate Intelligence | `weather-climate-service` | [localhost:8084/hello](http://localhost:8084/hello) |
| MS5 — Smart Irrigation Planning | `smart-irrigation-service` | [localhost:8085/hello](http://localhost:8085/hello) |
| MS6 — Water Consumption & Analytics | `water-consumption-analytics-service` | [localhost:8086/hello](http://localhost:8086/hello) |

## Run a service locally

Install JDK 21 and Maven 3.9 or later. Open a terminal at the repository root. For example, to start MS1:

```powershell
git fetch origin
git switch user-access-service
mvn -f Backend/user-access-service/pom.xml clean spring-boot:run
```

Wait for Spring Boot to log `Started UserAccessApplication`, then open [localhost:8081/hello](http://localhost:8081/hello). The response is `Hello from MS1`. For another module, substitute its branch, directory name, and URL from the table. Use the exact path `/hello` without a trailing slash.

The hello endpoints run independently of Angular, FastAPI, and any database. If the port is already in use, check the URL before starting another instance. Use `Ctrl+C` in the running service's terminal to stop it before restarting or switching branches.

## Run the dashboard and weather demo

The dashboard is on `angular-frontend`. With Node.js 24 and npm installed, run these commands from a checkout of that branch:

```powershell
cd Frontend
npm ci
npm start
```

Open [localhost:4200](http://localhost:4200). To run several modules alongside the dashboard, use separate checkouts or Git worktrees so that each component stays on its own branch.

FastAPI is on `weather-climate-service`. From the root of that checkout, with Python available, run:

```powershell
cd Backend/weather-climate-service/fastapi
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe -m uvicorn app:app --port 8000
```

With both weather processes running, open [localhost:8000/weather](http://localhost:8000/weather) for the direct FastAPI response and [localhost:8084/weather](http://localhost:8084/weather) for the response relayed by Spring Boot.

## Session 4 documentation

- [Presentation slides](Documentation/Presentation/AquaWise-Tunisia-Validation-1.pptx) and [defense guide](Documentation/SESSION4_DEFENSE_GUIDE.md)
- [Technical report (PDF)](Documentation/Technical-Document/Validation-1.pdf) and [design review](Documentation/SESSION4_DESIGN_REVIEW.md)
- [Architecture and UML diagrams](Documentation/Diagrams/README.md) and [data model](Documentation/DATA-MODEL.md)
- [Draft API contracts](Documentation/API-Contracts/README.md) and [team plan](Documentation/TEAM-PLAN.md)

Deployment files belong in `Infrastructure/`. See [CONTRIBUTING.md](CONTRIBUTING.md) and [AGENTS.md](AGENTS.md) for repository conventions.