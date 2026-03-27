# Implementation Plan

| Task | Description | Spec | Requirements |
|------|-------------|------|--------------|
| [x] 01 | Project Setup (Gradle, Kotlin, dependencies) | [task-01-project-setup.md](../specs/task-01-project-setup.md) | REQ-LLM-001 |
| [ ] 02 | Configuration Hierarchy (global/project/local) | [task-02-configuration.md](../specs/task-02-configuration.md) | REQ-CFG-001, REQ-CFG-002, REQ-CFG-003 |
| [ ] 03 | LLM Integration (Gemini API + streaming) | [task-03-llm-integration.md](../specs/task-03-llm-integration.md) | REQ-LLM-001, REQ-LLM-002, REQ-LLM-004 |
| [ ] 04 | CLI Interface (REPL + headless mode) | [task-04-cli-interface.md](../specs/task-04-cli-interface.md) | REQ-CLI-001, REQ-CLI-002, REQ-CLI-003, REQ-CLI-004 |
| [ ] 05 | Tool Calling Framework (registry + dispatch) | [task-05-tool-framework.md](../specs/task-05-tool-framework.md) | REQ-TOOL-001 |
| [ ] 06 | File Read and Edit Tools | [task-06-file-tools.md](../specs/task-06-file-tools.md) | REQ-TOOL-002, REQ-TOOL-004, REQ-TOOL-005 |
| [ ] 07 | Bash/Shell Tool | [task-07-bash-tool.md](../specs/task-07-bash-tool.md) | REQ-TOOL-002, REQ-TOOL-003 |
| [ ] 08 | Glob and Grep Tools | [task-08-search-tools.md](../specs/task-08-search-tools.md) | REQ-TOOL-002, REQ-TOOL-006, REQ-TOOL-007, REQ-SEARCH-001, REQ-SEARCH-002 |
| [ ] 09 | Token and Cost Tracking | [task-09-token-tracking.md](../specs/task-09-token-tracking.md) | REQ-LLM-003, REQ-COST-001, REQ-COST-002 |
| [ ] 10 | Permission System | [task-10-permissions.md](../specs/task-10-permissions.md) | REQ-PERM-001, REQ-PERM-002, REQ-PERM-003, REQ-PERM-004 |
| [ ] 11 | AGENTS.md Support | [task-11-agents-md.md](../specs/task-11-agents-md.md) | REQ-AGENTS-001, REQ-AGENTS-002 |
| [ ] 12 | Conversation History | [task-12-conversation-history.md](../specs/task-12-conversation-history.md) | REQ-HIST-001, REQ-HIST-002, REQ-HIST-003 |
| [ ] 13 | Context Window Management | [task-13-context-management.md](../specs/task-13-context-management.md) | REQ-CTX-001, REQ-CTX-002, REQ-CTX-003 |
| [ ] 14 | Skills System | [task-14-skills.md](../specs/task-14-skills.md) | REQ-SKILL-001, REQ-SKILL-002, REQ-SKILL-003 |
| [ ] 15 | MCP Support | [task-15-mcp.md](../specs/task-15-mcp.md) | REQ-MCP-001, REQ-MCP-002, REQ-MCP-003, REQ-MCP-004 |
| [ ] 16 | Subagents | [task-16-subagents.md](../specs/task-16-subagents.md) | REQ-SUB-001, REQ-SUB-002, REQ-SUB-003 |

## Dependency Order

```
01 → 02 → 03 → 04
            ↓
            05 → 06
            ↓    ↓
            ↓    07
            ↓    ↓
            ↓    08
            ↓
            09
            ↓
            10
            ↓
            11
            ↓
            12 → 13
            ↓
            14
            ↓
            15
            ↓
            16
```

### Detailed Dependencies

- **01** (Project Setup) — no dependencies, must be first
- **02** (Configuration) — depends on 01
- **03** (LLM Integration) — depends on 02 (needs config for API key/model)
- **04** (CLI Interface) — depends on 03 (needs LLM client to wire up)
- **05** (Tool Framework) — depends on 03 (needs LLM integration for tool call format)
- **06, 07, 08** (Built-in Tools) — depend on 05 (need tool registry); can be built in parallel
- **09** (Token Tracking) — depends on 03 (needs LLM response metadata)
- **10** (Permissions) — depends on 05 (integrates with tool dispatch)
- **11** (AGENTS.md) — depends on 02 (needs config for path override) + 03 (needs conversation context)
- **12** (Conversation History) — depends on 03 (needs conversation model)
- **13** (Context Management) — depends on 03 + 09 (needs token tracking + LLM for summarization)
- **14** (Skills) — depends on 02 + 04 (needs config + CLI for `/skillname` commands)
- **15** (MCP) — depends on 05 (registers tools in framework)
- **16** (Subagents) — depends on 05 + 03 (needs tool framework + LLM client to spawn agents)

### Parallel Opportunities

```
01 → 02 → 03 ──┬── 04
                ├── 05 ──┬── 06
                │        ├── 07  (tools can be parallel)
                │        ├── 08
                │        ├── 10
                │        ├── 15
                │        └── 16
                ├── 09
                ├── 11
                ├── 12 → 13
                └── 14
```
