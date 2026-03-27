# Task 09: Token and Cost Tracking

## Description
Implement token usage tracking and cost estimation per API call and per session.

## Requirements
- REQ-LLM-003, REQ-COST-001, REQ-COST-002

## Acceptance Criteria
- Track input tokens, output tokens, and total tokens per API call (from Gemini API response metadata)
- Accumulate totals across the session
- Estimate cost based on model pricing (configurable rates per input/output token)
- Expose current session stats: total input tokens, total output tokens, total cost
- Status line integration: provide formatted string for CLI status line
- Tests verify: per-call tracking, cumulative totals, cost calculation, formatting

## Notes
- Gemini API returns `usageMetadata` with `promptTokenCount` and `candidatesTokenCount`
- Cost rates should be configurable in config but have sensible defaults
