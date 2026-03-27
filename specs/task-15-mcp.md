# Task 15: MCP (Model Context Protocol) Support

## Description
Implement MCP server lifecycle management, tool discovery, and tool call forwarding.

## Requirements
- REQ-MCP-001, REQ-MCP-002, REQ-MCP-003, REQ-MCP-004

## Acceptance Criteria
- Launch MCP servers as child processes communicating over stdio (JSON-RPC over stdin/stdout)
- On startup, send `initialize` request and `tools/list` to discover available tools
- Register discovered MCP tools in the tool registry alongside built-in tools
- When model invokes an MCP tool, forward the `tools/call` request to the appropriate server and return the result
- MCP servers configured in project or global config (command, args, env)
- Graceful shutdown: send shutdown request on agent exit, kill process if unresponsive
- Tests verify: server launch, tool discovery, tool call forwarding, server shutdown, config parsing, error handling for crashed servers

## Notes
- MCP protocol spec: JSON-RPC 2.0 over stdio
- Consider using kotlinx-serialization for JSON-RPC message handling
