# Task 03: LLM Integration (Gemini API)

## Description
Implement the core LLM client that sends prompts to the Google Gemini API and receives responses, including streaming support.

## Requirements
- REQ-LLM-001, REQ-LLM-002, REQ-LLM-004

## Acceptance Criteria
- Gemini API client that sends conversation messages and receives responses
- System prompt sent as first message defining agent role and capabilities
- Streaming response support — tokens received incrementally via callback/flow
- Conversation message history maintained (user, model, tool roles)
- API key read from configuration
- Model name configurable (default: gemini-2.0-flash or similar)
- Tests verify: message formatting, system prompt inclusion, streaming callback invocation, error handling for API failures

## Notes
- Use Ktor HTTP client for API calls
- Gemini API uses `generateContent` and `streamGenerateContent` endpoints
- Tool declarations will be added in Task 05
