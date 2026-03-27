# Project Spec: AI Coding Agent Built in Kotlin

## Objective
- Build an AI Coding Agent

### High Level Requirements
It should have the following features:

1. It should support tool calls
2. It should support the AGENTS.md file
3. It should support Skills
4. It should support MCP
5. It should support subagents
6. It should support context window management (conversation compression/summarization when approaching limits)
7. It should support a permission system (auto-allow, prompt, deny per tool/action)
8. It should support streaming responses
9. It should support file reading and editing as built-in tools (single-file primitives, multi-file through orchestration)
10. It should support bash/shell command execution
11. It should support codebase search (glob patterns and content grep)
12. It should support conversation history (resume previous sessions)
13. It should support cost/token usage tracking
14. It should support a configuration file hierarchy (global, project, local settings)
15. It should support headless/non-interactive mode (CI/automation use cases)

## Tech Stack
- Kotlin
- Koog
