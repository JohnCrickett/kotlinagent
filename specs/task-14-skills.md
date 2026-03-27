# Task 14: Skills System

## Description
Implement skill discovery, registration, and invocation.

## Requirements
- REQ-SKILL-001, REQ-SKILL-002, REQ-SKILL-003

## Acceptance Criteria
- On startup, discover skill definitions from `.agent/skills/` directory and any additional configured skill directories
- Skill definition format: directory with a `prompt.md` file (skill name = directory name)
- User can invoke a skill by typing `/skillname` in the interactive prompt
- When invoked, load the skill's prompt and inject it into the conversation
- Discovered skills listed in system context so the model is aware of them
- Tests verify: skill discovery from default directory, skill discovery from configured directories, skill invocation, skill not found error, skills included in system context

## Notes
- Skills are similar to slash commands — they inject a predefined prompt
