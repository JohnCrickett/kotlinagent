# Task 10: Permission System

## Description
Implement the permission system that controls whether tools are auto-allowed, require user prompt, or are denied.

## Requirements
- REQ-PERM-001, REQ-PERM-002, REQ-PERM-003, REQ-PERM-004

## Acceptance Criteria
- Three permission modes per tool: `auto-allow`, `prompt`, `deny`
- Permission check before every tool execution
- When mode is `prompt`: display pending action details, wait for user Y/N input
- When mode is `deny`: block execution, return denial message to model
- When mode is `auto-allow`: execute without asking
- Permissions configurable per tool at global, project, and local config levels (merged via config hierarchy)
- Default permission for unknown tools: `prompt`
- In headless mode: all permissions treated as `auto-allow`
- Tests verify: auto-allow passes through, prompt mode blocks until input, deny mode blocks and returns message, config merge precedence, headless override

## Notes
- Integrate with tool framework from Task 05 — permission check happens in the dispatch layer
