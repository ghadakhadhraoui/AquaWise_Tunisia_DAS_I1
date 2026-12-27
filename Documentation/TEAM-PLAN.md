# Team allocation and planning

Confirmed module owners are Yesmine Fattoum (MS1), Ghada Khadhraoui (MS2), Noor Al Yaqeen Babay (MS3), Omar Hlal (MS4), Emna Dridi (MS5), Firas Hassine (MS6). Badi3a (Badia Bouhdid, GitHub badi3a) is the professor, not a student owner. Student GitHub identities and shared responsibilities must be confirmed separately. Each module owner presents only their own module, in at most one minute. Shared work needs a named owner and reviewer.

| Slot | Module | Proposed shared responsibility | Name / GitHub |
| --- | --- | --- | --- |
| Student 1 | MS1 Farm & Plot Management | Keycloak and Gateway security review | Yesmine Fattoum / handle pending |
| Student 2 | MS2 Agro-Environment | Environmental provenance and provider fixtures | Ghada Khadhraoui / handle pending |
| Student 3 | MS3 Crop Suitability & Seasons | Eureka and Config design | Noor Al Yaqeen Babay / handle pending |
| Student 4 | MS4 Water Demand Estimates | Units, plan contracts and version review | Omar Hlal / handle pending |
| Student 5 | MS5 Seasonal Water Budget & Supply | Consumer idempotency review | Emna Dridi / handle pending |
| Student 6 | MS6 Irrigation Journal & Analytics | Docker design and shared Python coordination | Firas Hassine / handle pending |

The whole team owns Angular, Python, the README and presentation review. Assign a Python implementation lead, model/licence reviewer, field-photo evaluation owner and one presenter. MS4–MS6 have heavier integration work; give lighter module owners a larger share of platform tasks.

## Task tracking

The user confirms that GitHub issues, project tracking and contribution evidence have been completed. This is recorded as team confirmation, not a new remote audit. Keep the live issues, board and genuine member commits ready for the defense. The supplied screenshot shows professor badi3a as a collaborator; Emna's invitation was pending at capture time. Accepting an invitation is separate from assigning module ownership.

All six module assignments are confirmed by the team. Student GitHub handles still need explicit identity confirmation. Shared-task responsibilities in the table remain proposals.

## Provisional schedule

| Stage | Planned output | Dependency |
| --- | --- | --- |
| Session 4 review | Named owners, frozen contracts, approved design, repository and Blackboard package | Professor confirmation and team review |
| Session 5 | Gateway and business API increment | Design approval |
| Session 6 | Synchronous calls and failures | Agreed contracts |
| Session 7 | RabbitMQ events and duplicate/revision tests | Stable payloads |
| Session 8 | Keycloak authorization tests | Owner model |
| Session 9 | Docker Compose and reproducible startup | Compatible versions |
| Session 10 | End-to-end demo and individual defense | Genuine student contributions |

The session sequence follows the original AWD deck. It is a future plan, with no new business development performed in this migration.

## Main risks

| Risk | Impact | Proposed response |
| --- | --- | --- |
| Shared Python and database requirement unresolved | Architecture may need revision | Ask professor before implementing inference |
| Shared-task ownership | Shared responsibilities are still unconfirmed | Each student reviews and commits authentic work |
| Plan/profile version gaps | Consumers may disagree on values | Freeze D07–D14 before coding |
| Environmental/model uncertainty | Outputs may mislead farmers | Sources, UNKNOWN, scenarios and screening limits |
| Spring Cloud compatibility | Infrastructure may fail later | Confirm workshop versions and supported release train |
| Local-only runnable migration | Submission may omit latest work | Agree the code submission branch, show the confirmed GitHub evidence and submit once |
