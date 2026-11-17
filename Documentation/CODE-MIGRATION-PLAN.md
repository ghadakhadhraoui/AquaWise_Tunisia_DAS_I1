# Validation 1 code preservation and migration plan

The user clarified the scope after migration commit 914d670. Current work covers design, UML, contracts, documentation, presentation and repository organization. Existing code may be inspected, compiled and tested. Any further source or executable configuration edit, including restoration of earlier source, requires explicit user approval. No new functionality is authorized.

## Current code state

Commit 914d670 already renamed six Java projects, packages, application classes and application names. It preserved their hello messages and default ports. It also imported the existing Angular dashboard from angular-frontend, updated its module labels, removed the previous weather demonstration sections and proxy entries, and introduced shared FastAPI process health. These changes predate the strict scope clarification. They are implementation/configuration changes and must remain visible in the migration record.

The latest scope clarification has not changed any Java, Angular, Python, controller, Maven, database, security or infrastructure file. The earlier code changes have not been silently reverted. The original branches and recovery tag remain available.

## Adopted migration decision

The user explicitly decided to retain the entire migration, including Java, Angular and Python changes in commit 914d670. Restoration is cancelled. The existing module branches and checkpoint remain historical recovery references. Further executable changes still require approval.

## Design mapping independent of code migration

The new business responsibilities remain the team design. Their relationship to the prior initialized code is a proposed student-slot mapping, not evidence that the business functionality exists.

| Slot | Existing historical branch/project | Proposed domain |
| --- | --- | --- |
| MS1 | user-access-service | Farm & Plot Management |
| MS2 | farm-field-service | Agro-Environment |
| MS3 | crop-soil-service | Crop Suitability & Seasons |
| MS4 | weather-climate-service | Water Demand Estimates |
| MS5 | smart-irrigation-service | Seasonal Water Budget & Supply |
| MS6 | water-consumption-analytics-service | Irrigation Journal & Analytics |

During Validation 1, keep proposed folder/package names and diagram labels separate from observed implementation paths. Any further source renames, dashboard changes or Python changes need user approval before editing code. The earlier weather sample retirement is part of the retained migration. Folder organization must preserve the source content and working build references.

## Deferred implementation work

| Proposed change | Design evidence to prepare now | Implementation gate |
| --- | --- | --- |
| Any further project/package/application rename | Record the requested change and affected references | Separate user approval; the migration renames are retained |
| Any further Angular label or routing change | Record the requested screen/routing changes | Separate user approval; current migrated frontend is retained |
| Add domain entities, repositories and business APIs | UML, ownership, endpoint/status and validation contracts | Professor design approval and explicit development authorization |
| Add databases and JPA mappings | Database justification, keys and local relationship design | Approval and agreed versions |
| Add Gateway, Eureka, Config, Keycloak and Docker services | Architecture, route/security boundaries and deployment plan | Approval of infrastructure work |
| Add OpenFeign and RabbitMQ behavior | Calls, payloads, timeouts, duplicate and revision rules | Approved integration contracts and development authorization |
| Replace weather Python with leaf screening through MS6 | Proposed inference contract, ownership, model/licence/test plan and limitations | Professor scope decision and explicit implementation approval |

## Permitted verification

Compile and test the existing applications without changing source. Check hello responses and health, build the existing Angular project and inspect its real responses. Use temporary ports when existing demo instances occupy the defaults. Keep test output and dependencies ignored. Report the actual checkout and behavior tested. Do not present a successful hello response as evidence of business implementation, security, databases or pretrained inference.

## Current authorization

The migration is retained by explicit user decision. Continue the Validation 1 design audit and document proposed future code work. Publishing requires a separate approval. Preserve all existing executable files during this audit.
