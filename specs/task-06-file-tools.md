# Task 06: File Read and Edit Tools

## Description
Implement the built-in file read and file edit tools.

## Requirements
- REQ-TOOL-002 (partial), REQ-TOOL-004, REQ-TOOL-005

## Acceptance Criteria
- **File Read tool**: reads file contents, supports optional line range (startLine, endLine), returns contents with line numbers
- **File Edit tool**: applies string replacement (old_string → new_string) in a target file, confirms success/failure
- File read returns error message for non-existent files
- File edit fails if old_string is not found or not unique (unless replace_all flag set)
- Both tools registered in tool registry with proper schemas
- Tests verify: read full file, read line range, read non-existent file, edit with unique match, edit with no match, edit with multiple matches

## Notes
- File paths should be resolved relative to the working directory
