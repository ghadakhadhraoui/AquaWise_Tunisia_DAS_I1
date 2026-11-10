# AquaWise Tunisia contributor conventions

## Validation 1 (Session 4)

- Keep work focused on structure, architecture diagrams, draft API contracts, and validation documents. Wait for the implementation phase before adding business logic or generating Spring Boot applications.
- Use the exact service and directory names listed in the root README.
- Place presentation material, diagrams, API contracts, and technical documentation in their respective directories under `Documentation/`.
- Treat service boundaries as proposals until the team agrees on them. Record shared decisions in `Documentation/Technical-Document/` and draft interfaces in `Documentation/API-Contracts/`.

## Shared repository workflow

- Run `git status --short --untracked-files=all` and inspect the files you plan to touch before editing. Preserve existing and uncommitted work. Coordinate with the owner before changing shared files or another student's work.
- Keep each change focused on the agreed task. When implementation starts, put service-specific code and tests in that service's directory. Coordinate changes to service contracts with their consumers.
- Keep credentials, local environment overrides, and generated build output out of Git. Use example configuration with placeholders when needed.
- Keep a directory's `.gitkeep` until it contains another file intended for version control.
- Obtain explicit approval before creating commits or pushing changes.
