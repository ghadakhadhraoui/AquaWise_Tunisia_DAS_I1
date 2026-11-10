# AquaWise Tunisia

AquaWise Tunisia is an academic Spring Boot microservices project organized by a team of six students. This scaffold is for **Validation 1 (Session 4)** and records the planned structure and service boundaries.

## Repository layout

| Path | Purpose |
| --- | --- |
| `Backend/` | Spring Boot service directories |
| `Frontend/` | Frontend workspace |
| `Documentation/Presentation/` | Validation slides and supporting material |
| `Documentation/Diagrams/` | Architecture and service interaction diagrams |
| `Documentation/API-Contracts/` | Draft API and integration contracts |
| `Documentation/Technical-Document/` | Technical report and design decisions |
| `Infrastructure/` | Future environment and deployment configuration |

## Planned backend services

| Directory under `Backend/` | Planned responsibility |
| --- | --- |
| `common-user-service/` | User accounts and profiles |
| `ms1-farm-service/` | Farms and plots |
| `ms2-crop-soil-service/` | Crop and soil information |
| `ms3-weather-service/` | Weather information |
| `ms4-irrigation-service/` | Irrigation planning |
| `ms5-analytics-service/` | Analytics and reporting |

The service boundaries are working assumptions for the team to review during Validation 1.

## Verify the scaffold

From the repository root in PowerShell, run:

```powershell
tree /F /A
git status --short --untracked-files=all
```

Check for the six backend service directories, four documentation subdirectories, `Frontend/`, and `Infrastructure/`. Each leaf directory contains a `.gitkeep` placeholder so Git can track the layout when the team is ready to commit. This milestone contains no runnable applications.
