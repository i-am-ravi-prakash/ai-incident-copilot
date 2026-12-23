# Incident Copilot

Read `docs/development/AI_Incident_Copilot_Codex_Project_Spec.md` and `docs/development/PROJECT_PROGRESS.md` before changes. Follow the phases and record exact validation results in the progress file.

- Use Java 21 and the root Maven Wrapper. Run `./mvnw verify` for the reactor.
- Use Flyway for schema changes, contract DTOs across services, and bounded operations outside database transactions.
- Keep demo and live validation distinct. Never place credentials or evaluation labels in model context.
- Keep work local and preserve existing files and volumes.
