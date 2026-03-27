# Learnings

- Ktor 3 MockEngine: use `(request.body as TextContent).text` to capture request body in tests (not `toByteArray()`)
- GeminiClient accepts optional `HttpClientEngine` for testability
- Gemini API endpoints: `generateContent` for single response, `streamGenerateContent?alt=sse` for streaming (SSE format)
- LLM models are in `dev.kotlinagent.llm` package: `Message`, `Role`, `GeminiClient`, `LlmResponse`, `GeminiApiException`
- ktlint auto-format with `./gradlew ktlintFormat` before checking
- Clikt 5: `parse()` and `main()` are extension functions — must `import com.github.ajalt.clikt.core.parse`
- Clikt 5: constructor only accepts `name`, other config moved to overridable properties
- `LlmClient` interface in `dev.kotlinagent.cli` package — `GeminiClient` implements it; use for testability with `FakeLlmClient`
- `SessionRunner` accepts `inputReader: () -> String?` and `outputWriter: (String) -> Unit` for testability
- Kotlin: overriding functions cannot specify default parameter values — defaults must be on the interface
