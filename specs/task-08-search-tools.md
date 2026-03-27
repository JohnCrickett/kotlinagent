# Task 08: Glob and Grep Tools

## Description
Implement the built-in codebase search tools: glob (file pattern matching) and grep (content search).

## Requirements
- REQ-TOOL-002 (partial), REQ-TOOL-006, REQ-TOOL-007, REQ-SEARCH-001, REQ-SEARCH-002

## Acceptance Criteria
- **Glob tool**: accepts a glob pattern, returns matching file paths sorted by modification time
- **Grep tool**: accepts a regex pattern, optional file type filter, optional context lines count; returns matching file paths and/or matching lines with line numbers
- Glob supports patterns like `**/*.kt`, `src/**/*.md`
- Grep supports regex, glob file filter, output modes (files only, content with lines)
- Both registered in tool registry with proper schemas
- Tests verify: glob matching, glob sort order, grep regex matching, grep with file filter, grep with context lines, no matches case

## Notes
- Use `java.nio.file` for glob matching and `java.util.regex` for grep
- Consider using ripgrep as external process for grep if available, with fallback to Java implementation
