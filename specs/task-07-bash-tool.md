# Task 07: Bash/Shell Tool

## Description
Implement the built-in bash/shell command execution tool.

## Requirements
- REQ-TOOL-002 (partial), REQ-TOOL-003

## Acceptance Criteria
- Execute shell commands in a subprocess
- Return stdout, stderr, and exit code to model
- Support optional timeout (default: 120 seconds)
- Working directory persists between calls within a session
- Kill process on timeout and return timeout error
- Registered in tool registry with proper schema
- Tests verify: simple command execution, stdout/stderr capture, exit code returned, timeout handling, working directory persistence

## Notes
- Use `ProcessBuilder` for subprocess execution
- Be mindful of security — this is controlled by the permission system (Task 10)
