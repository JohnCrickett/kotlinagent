## Commands
- Build: `./gradlew build` (compiles the project and runs all checks)
- Test: `./gradlew test` (runs the tests. Tests must pass before a task is considered complete)
- Single test: `./gradlew test --tests "fully.qualified.TestClassName"` (run a specific test class)
- Lint: `./gradlew ktlintCheck` (check Kotlin code style)
- Lint fix: `./gradlew ktlintFormat` (auto-fix Kotlin code style issues)
- Clean: `./gradlew clean` (remove build artifacts)

## Project Structure
- `src/main/kotlin/` – main Kotlin source code
- `src/main/resources/` – application resources and configuration
- `src/test/kotlin/` – test source code
- `build.gradle.kts` – Gradle build configuration (Kotlin DSL)
- `settings.gradle.kts` – Gradle settings
- `spec/` – project specifications
- `design/` – design documents
- `plan/` – implementation plans

## Process
 - Always write tests before implementing functionality.
 - Always ask before adding dependencies.
 - Always ask before modifying existing tests.
 - Never change a test to make it pass.
