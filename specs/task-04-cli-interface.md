# Task 04: CLI Interface

## Description
Implement the interactive terminal REPL and headless mode for the agent CLI.

## Requirements
- REQ-CLI-001, REQ-CLI-002, REQ-CLI-003, REQ-CLI-004

## Acceptance Criteria
- Interactive mode: user types messages, receives streamed responses displayed in terminal
- Headless mode: accepts input from stdin or `--prompt` CLI argument, outputs response, exits with appropriate code
- CLI argument parsing with Clikt: `--headless`, `--prompt <text>`, `--config <path>`, `--resume <session-id>`
- Status line displayed showing: current model name, token usage, session cost
- Headless mode auto-allows all tool permissions
- Graceful exit on Ctrl+C / EOF
- Tests verify: CLI argument parsing, headless mode input/output, status line formatting

## Notes
- Use JLine for interactive terminal input (line editing, history)
- Streaming output should display tokens as they arrive (no buffering)
