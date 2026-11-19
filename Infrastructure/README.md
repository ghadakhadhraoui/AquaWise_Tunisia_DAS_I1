# AquaWise Tunisia Infrastructure

Infrastructure design is part of Validation 1. Runtime infrastructure implementation will follow design approval.

## Team

| Module | Responsibility | Student |
| --- | --- | --- |
| MS1 | Farm & Plot Management | Yesmine Fattoum |
| MS2 | Agro-Environment | Ghada Khadhraoui |
| MS3 | Crop Suitability & Seasons | Noor Al Yaqeen Babay |
| MS4 | Water Demand Estimates | Omar Hlal |
| MS5 | Seasonal Water Budget & Supply | Emna Dridi |
| MS6 | Irrigation Journal & Analytics | Firas Hassine |

Professor: Badi3a (Badia Bouhdid).

Infrastructure and shared Python responsibilities still need team confirmation. Module ownership does not assign platform tasks automatically.

See the [project README](../README.md) and [team plan](../Documentation/TEAM-PLAN.md) for the architecture and proposed shared responsibilities.

## Runnable Hello registry

The Java 17 [Eureka registry](eureka-server/README.md) runs on port 8761. From the repository root use Start-HelloDemo.ps1 -WithEureka to build and start it with six Hello services. No MySQL, Keycloak or Config Server is required for this evaluation.
