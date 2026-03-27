# Task 01: Project Setup

## Description
Set up the Kotlin/Gradle project structure with all required dependencies and build configuration.

## Requirements
- REQ-LLM-001 (partial — Gemini API dependency)

## Acceptance Criteria
- `build.gradle.kts` configured with Kotlin DSL, targeting JVM 21
- Dependencies: Kotlin coroutines, kotlinx-serialization, Ktor client (for HTTP/Gemini API), JLine (terminal input), Clikt (CLI argument parsing), ktlint plugin
- `settings.gradle.kts` with project name
- Source directories created: `src/main/kotlin/`, `src/main/resources/`, `src/test/kotlin/`
- Main application entry point class exists and compiles
- `./gradlew build` succeeds with no errors
- `./gradlew test` succeeds (even if no tests yet)

## Notes
- Use Koog framework as specified in the tech stack if applicable, otherwise standard Kotlin + Ktor
- Ask user before adding any dependency not listed here
