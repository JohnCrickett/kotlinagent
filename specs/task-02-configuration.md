# Task 02: Configuration Hierarchy

## Description
Implement the three-level configuration system (global, project, local) with file loading and merge logic.

## Requirements
- REQ-CFG-001, REQ-CFG-002, REQ-CFG-003

## Acceptance Criteria
- Configuration data class supporting: API key, model name, permission modes map, MCP servers list, skill directories list, context window thresholds
- Load config from three locations: `~/.agent/config`, `.agent/config`, `.agent/config.local`
- Local overrides project, project overrides global
- Config file format: JSON (using kotlinx-serialization)
- Missing config files are silently skipped
- Tests verify: loading single file, merge precedence, missing files handled gracefully, all config fields parsed correctly

## Notes
- This is a foundational module used by nearly every other task
