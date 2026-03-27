# Task 11: AGENTS.md Support

## Description
Implement discovery and loading of the AGENTS.md file to include as context for the agent.

## Requirements
- REQ-AGENTS-001, REQ-AGENTS-002

## Acceptance Criteria
- On startup, search for `AGENTS.md` in the project root (working directory)
- If found, include its contents in the conversation as an early user message or appended to system prompt
- Support path override via configuration (`agents_md_path` config key)
- If file not found and no override configured, silently continue without it
- Tests verify: file found and loaded, file not found handled, config override path used, contents included in conversation

## Notes
- The AGENTS.md contents should be preserved during context compression (Task 13)
