# AquaWise contributor conventions

## Current design

The six module names and folders in README.md are the adopted team architecture. Documentation/References contains immutable supplied sources; record corrections in REFERENCE-DECISIONS.md. Proposed business entities are not implemented Java classes. Keep IMPLEMENTED, VERIFIED, PROPOSED and NEEDS PROFESSOR CONFIRMATION distinct.

## Branches and preservation

The migration branch is migration/validation1-new-architecture-2026-11-17, based on project_presentation at 62beb5e. It temporarily contains all initialized components for review. Recovery tag checkpoint/pre-architecture-migration-2026-11-17 preserves the original checkout. The historical module branches are user-access-service, farm-field-service, crop-soil-service, weather-climate-service, smart-irrigation-service, and water-consumption-analytics-service. angular-frontend is the historical frontend branch. Do not rename, delete or merge these branches automatically. They retain earlier business meanings; the team must approve future branch ownership and rollout.

Check git status before editing and preserve uncommitted work. Keep each future module's code on the branch agreed with its owner. Obtain explicit approval before pushes or merges. This task authorizes a local migration commit only. Never push to main or project_presentation as part of migration, force-push, rewrite teammates' history or fabricate student contributions.

## Implementation boundaries

The user's strict Validation 1 instruction requires approval before any further change to existing executable code or configuration, including Java/Python source, controllers, package names, Maven dependencies, Angular source/proxies, database/security settings or infrastructure services. Inspection, compilation and testing are allowed. Limit current edits to architecture design, UML, API contracts, documentation, presentation and organization that preserves source content. Record necessary code changes in Documentation/CODE-MIGRATION-PLAN.md. Preserve existing hello endpoints and Angular behavior. Do not add functionality or silently revert previously committed source changes.

Keep this milestone focused on initialized projects, contracts, diagrams and documentation. Preserve hello responses and ports 8081–8086. Do not implement domain APIs, equations, model inference, databases, auth or messaging before design approval. MS4 alone owns crop-water-demand equations; MS5/MS6 have distinct delivery/journal volume conversions. Every service owns its database. Cross-service IDs are not foreign keys. Private data requires a validated user JWT and ownership check. Python receives image and crop code only through the proposed MS6 route.

## Verification

Run existing Maven tests and startup HTTP checks after structural changes, build Angular and check actual status responses. Render all Mermaid diagrams before retiring predecessors. Review presentation notes and the technical report together. Record failures and untested checks honestly in Documentation/VERIFICATION.md. Keep credentials, dependency directories, environments, build output, logs and QA images outside Git.

## Migration acceptance

The user explicitly accepted all Java, Angular and Python changes in commit 914d670. Retain that migration. Current authorization covers documentation commits, UML/use-case diagrams, contracts and the Validation 1 audit. Ask before publishing and before any further executable code/configuration changes.
