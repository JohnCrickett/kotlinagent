# Task 05: Tool Calling Framework

## Description
Implement the tool call parsing, dispatch, and result handling framework that connects model tool calls to tool implementations.

## Requirements
- REQ-TOOL-001

## Acceptance Criteria
- Tool registry: register tools by name with schema (parameters, description)
- Parse tool calls from Gemini API response (function calling format)
- Dispatch tool call to registered handler
- Return tool result back to model in correct format
- Support multiple tool calls in a single model response
- Tool interface/abstract class that all tools implement
- Tool declarations sent to Gemini API in request
- Tests verify: tool registration, tool call parsing, dispatch to correct handler, result formatting, multiple tool calls in one response

## Notes
- Gemini uses `functionCall` and `functionResponse` parts in its API
- This task creates the framework; individual tools are implemented in subsequent tasks
