# Requirements Specification: AI Coding Agent

## 1. LLM Integration

**REQ-LLM-001**: The system shall send user prompts to the Google Gemini API and return the model's response.

**REQ-LLM-002**: The system shall support streaming responses from the Gemini API, displaying tokens to the user as they arrive.

**REQ-LLM-003**: The system shall track and display token usage and estimated cost per session.

**REQ-LLM-004**: When a conversation starts, the system shall send a system prompt to the model that defines the agent's role, capabilities, available tools, and behavioral guidelines.

## 2. Tool Calling

**REQ-TOOL-001**: When the model response contains a tool call, the system shall parse the tool call, execute the corresponding tool, and return the result to the model.

**REQ-TOOL-002**: The system shall support the following built-in tools:
- File read (read file contents)
- File edit (apply edits to a file)
- Bash/shell command execution
- Glob (file pattern matching search)
- Grep (content search across files)

**REQ-TOOL-003**: When a bash/shell tool call is received, the system shall execute the command in a subprocess and return stdout, stderr, and the exit code to the model.

**REQ-TOOL-004**: When a file read tool call is received, the system shall return the file contents (or a specified range of lines) to the model.

**REQ-TOOL-005**: When a file edit tool call is received, the system shall apply the specified text replacement to the target file and confirm the result to the model.

**REQ-TOOL-006**: When a glob tool call is received, the system shall return file paths matching the given glob pattern.

**REQ-TOOL-007**: When a grep tool call is received, the system shall return file paths and/or matching lines for the given regex pattern.

## 3. AGENTS.md Support

**REQ-AGENTS-001**: When the agent starts in a project directory, the system shall search for an `AGENTS.md` file in the project root and, if found, include its contents as the first user prompt.

**REQ-AGENTS-002**: While an `AGENTS.md` file path override is configured, the system shall use the configured path instead of the default project root location.

## 4. Skills

**REQ-SKILL-001**: When the agent starts, the system shall discover skill definitions from the default directory (`.agent/skills/`) and any configured skill directories.

**REQ-SKILL-002**: When the user invokes a skill by name (e.g., `/skillname`), the system shall load the skill's prompt and execute it within the current conversation context.

**REQ-SKILL-003**: The system shall make discovered skills available to the model as part of the system context so the model can suggest or invoke them.

## 5. MCP (Model Context Protocol)

**REQ-MCP-001**: The system shall support launching MCP servers as child processes communicating over stdio (stdin/stdout).

**REQ-MCP-002**: When an MCP server is configured, the system shall discover the server's available tools at startup and register them as callable tools for the model.

**REQ-MCP-003**: When the model invokes an MCP tool, the system shall forward the call to the appropriate MCP server and return the result to the model.

**REQ-MCP-004**: The system shall support configuring MCP servers via the project or global configuration file.

## 6. Subagents

**REQ-SUB-001**: When the model requests a subagent, the system shall spawn an independent agent instance with its own conversation context.

**REQ-SUB-002**: The system shall pass the subagent's final result back to the parent agent's conversation.

**REQ-SUB-003**: The system shall limit subagent nesting depth to a configurable maximum (default: 3).

## 7. Context Window Management

**REQ-CTX-001**: The system shall track the total token count of the current conversation.

**REQ-CTX-002**: When the conversation token count exceeds a configurable threshold percentage of the model's context window, the system shall compress or summarize earlier messages to stay within limits.

**REQ-CTX-003**: While compressing conversation history, the system shall preserve the system prompt, the contents of the AGENTS.md, details of the MCPs and Skills, a summary of the previous prompts and responses, the most recent user message, and any active tool call results.

## 8. Permission System

**REQ-PERM-001**: The system shall support three permission modes per tool/action: auto-allow, prompt (ask user), and deny.

**REQ-PERM-002**: When a tool call is received and the tool's permission mode is set to "prompt", the system shall display the pending action and wait for user approval before executing.

**REQ-PERM-003**: When a tool call is received and the tool's permission mode is set to "deny", the system shall block execution and inform the model that the action was denied.

**REQ-PERM-004**: The system shall allow permission modes to be configured per tool at global, project, and local configuration levels.

## 9. Codebase Search

**REQ-SEARCH-001**: When a glob search is requested, the system shall return matching file paths sorted by relevance (e.g., modification time).

**REQ-SEARCH-002**: When a grep search is requested, the system shall support regex patterns, file type filters, and context lines around matches.

## 10. Conversation History

**REQ-HIST-001**: When a conversation ends, the system shall persist the conversation history to a local storage location.

**REQ-HIST-002**: When the user requests to resume a previous session, the system shall load the stored conversation history and restore the conversation context.

**REQ-HIST-003**: The system shall provide a way to list previous conversation sessions.

## 11. Cost and Token Tracking

**REQ-COST-001**: The system shall track input tokens, output tokens, and total tokens for each API call.

**REQ-COST-002**: The system shall display cumulative token usage and estimated cost for the current session.

## 12. Configuration Hierarchy

**REQ-CFG-001**: The system shall support a three-level configuration hierarchy: global (~/.agent/config), project (.agent/config in project root), and local (.agent/config.local).

**REQ-CFG-002**: When resolving a configuration value, the system shall apply local overrides over project settings, and project settings over global defaults.

**REQ-CFG-003**: The system shall support configuring at minimum: LLM API key, model name, permission modes, MCP servers, skill directories, and context window thresholds.

## 13. CLI Interface

**REQ-CLI-001**: The system shall provide an interactive terminal mode where the user can type messages and receive streamed responses.

**REQ-CLI-002**: The system shall provide a headless/non-interactive mode accepting input from stdin or command-line arguments, suitable for CI/automation use cases.

**REQ-CLI-003**: When running in headless mode, the system shall use auto-allow permissions for all configured tools and exit with an appropriate exit code upon completion.

**REQ-CLI-004**: The system shall display a status line showing current model, token usage, and session cost.
