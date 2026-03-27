# Task 12: Conversation History

## Description
Implement persistence of conversation history and session resumption.

## Requirements
- REQ-HIST-001, REQ-HIST-002, REQ-HIST-003

## Acceptance Criteria
- On conversation end (exit or Ctrl+C), persist conversation history to local storage (`~/.agent/sessions/` or `.agent/sessions/`)
- Each session stored with unique ID and timestamp
- Resume a previous session by ID: load stored messages and restore conversation context
- List previous sessions: display session ID, timestamp, and first user message preview
- Storage format: JSON file per session
- Tests verify: session save, session load/resume, session listing, session ID uniqueness, graceful handling of corrupted session files

## Notes
- Session files may grow large — consider storing only essential messages (not intermediate tool results in full)
