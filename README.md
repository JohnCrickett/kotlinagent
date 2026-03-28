# Kotlin Agent

A CLI-based AI coding agent built in Kotlin, powered by the Gemini API. It provides an interactive REPL and a headless mode for automated tasks, with built-in tools for file operations, shell commands, and code search.

## Features

- **Interactive REPL** and **headless mode** for single-prompt execution
- **Built-in tools**: file read/edit, bash/shell execution, glob and grep search
- **Subagents**: spawn independent sub-agents to handle complex subtasks
- **MCP support**: integrate external tools via the Model Context Protocol
- **Skills system**: define reusable prompt templates invoked with `/skillname`
- **AGENTS.md**: project-level instructions automatically injected into conversations
- **Permission system**: configurable allow/deny/ask per tool
- **Session persistence**: save and resume conversations
- **Token and cost tracking**: per-turn usage and cost reporting
- **Context window management**: automatic conversation compression when approaching limits
- **Configuration hierarchy**: global, project, and local config with environment variable overrides

## Prerequisites

- JDK 21+
- A Gemini API key

## Quick Start

1. Set your API key:

   ```sh
   export GEMINI_API_KEY=your-api-key
   ```

   Or add it to a config file (see [Configuration](#configuration) below).

2. Run the agent:

   ```sh
   ./gradlew run --console=plain -q
   ```

3. Start chatting at the `>` prompt. Type `/quit` or `/exit` to exit.

## Usage

### Interactive Mode (default)

```sh
./gradlew run --console=plain -q
```

### Headless Mode

Run a single prompt and exit:

```sh
./gradlew run --console=plain -q --args="--prompt 'Explain this project'"
```

### CLI Options

| Option | Description |
|--------|-------------|
| `--prompt <text>` | Run in headless mode with the given prompt |
| `--headless` | Run in headless mode (reads prompt from stdin) |
| `--config <path>` | Path to a specific config file |
| `--resume <id>` | Resume a previous session by ID |

### Skills

Place a directory containing a `prompt.md` file in `.agent/skills/`:

```
.agent/skills/
  review/
    prompt.md
```

Then invoke it in the REPL with `/review`.

### AGENTS.md

Create an `AGENTS.md` file in your project root to provide project-level instructions that are automatically included in every conversation.

## Configuration

Configuration is loaded from three locations, merged in order (later values override earlier):

1. **Global**: `~/.agent/config`
2. **Project**: `.agent/config`
3. **Local**: `.agent/config.local`

All files use JSON format:

```json
{
  "apiKey": "your-api-key",
  "model": "gemini-2.5-flash",
  "permissionModes": {
    "bash": "ask",
    "file_edit": "allow"
  },
  "mcpServers": [
    {
      "name": "example",
      "command": "npx",
      "args": ["-y", "example-mcp-server"]
    }
  ],
  "skillDirectories": ["./custom-skills"],
  "maxSubagentDepth": 3,
  "contextWindowMax": 128000,
  "contextWindowWarningThreshold": 0.8,
  "agentsMdPath": ""
}
```

The `GEMINI_API_KEY` environment variable overrides the `apiKey` config field.

### Permission Modes

Each tool can be set to one of three modes:

- `"allow"` -- execute without prompting
- `"deny"` -- block execution
- `"ask"` -- prompt the user for confirmation

Tools without an explicit mode default to prompting in interactive mode and allowing in headless mode.

## Built-in Tools

| Tool | Description |
|------|-------------|
| `bash` | Execute shell commands |
| `file_read` | Read file contents |
| `file_edit` | Edit files with search-and-replace |
| `glob` | Find files by glob pattern |
| `grep` | Search file contents by regex |
| `subagent` | Spawn an independent sub-agent for a subtask |

## Build and Test

```sh
# Build the project
./gradlew build

# Run tests
./gradlew test

# Run a specific test class
./gradlew test --tests "dev.kotlinagent.tool.SubagentToolTest"

# Lint check
./gradlew ktlintCheck

# Auto-fix lint issues
./gradlew ktlintFormat

# Clean build artifacts
./gradlew clean
```

## Project Structure

```
src/main/kotlin/          Main source code
  dev/kotlinagent/
    cli/                  CLI interface and session runner
    config/               Configuration loading and merging
    llm/                  LLM client, message models, context management
    mcp/                  MCP server integration
    session/              Session persistence
    skill/                Skills system
    tool/                 Tool framework and built-in tools
src/test/kotlin/          Tests
specs/                    Task specifications
plans/                    Implementation plans
```
