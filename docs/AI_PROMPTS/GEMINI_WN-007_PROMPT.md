# Gemini Task Prompt — WN-007 Local IPC / Security Review

**Active reassignment (2026-12-15):** Grok's usage limit ended before a WN-007 review report was delivered. The project owner reassigned WN-007 to Gemini. Grok's completed WN-006C remains credited to Grok and merged in PR #68.

Paste the Universal Agent Prompt first, then this task prompt. Attach `GEMINI_WN-007_SOURCE_BUNDLE.txt` so the exact current source snapshot and governance documents are actually visible in your chat.

## Assignment
- Task: WN-007
- Base main SHA / source snapshot: `f43b5a422a69d740ab6060fcca7050bd56907cd9`
- Suggested branch (GIT_PR only if genuinely available): `agent/gemini/wn-007-transport-security-review`
- Report: `agent-reviews/gemini/WN-007-transport-security-review.md`
- Exact allowed source files (read-only):
  - `windows/core/src/main.rs`
  - `windows/src/Mark33.Windows.App/Services/BoundedJsonLineReader.cs`
  - `windows/src/Mark33.Windows.App/Services/BoundedJsonBufferWriter.cs`

## Review objective
Perform a threat-focused review of only these three files:
- Confirm what the Rust entry point does; do not infer behavior of modules it only declares.
- Check the reader's 64 KiB byte limit, one-byte CRLF allowance, strict UTF-8 decoding, empty-line behavior and EOF handling.
- Check the fixed-capacity serializer writer, 4 KiB scratch allowance, size-hint handling, WrittenMemory bound and written-length validation.
- Assess malformed/oversized frames, partial lines, allocation bounds and local DoS considerations that are provable from the assigned files.
- Mark service dispatch, protocol parsing, arbitrary shell/network listener, stderr behavior and other out-of-scope behavior NOT VERIFIED where these files cannot establish them.
- Preserve consent and OS security boundaries. Never propose covert monitoring, remote arbitrary shell, permission bypass or cloud relay.

## Required report
Threat model/boundary; findings by severity with exact location, trigger, impact and minimum mitigation; byte/framing/encoding/capacity matrix; positive controls and remaining gaps; exact commands/tests actually run or NOT RUN; complete proposed append-only changelog in Phase 2.

## Phase commands
- START PHASE 0 — WN-007
- START NEXT PHASE — WN-007
- START PHASE 2 — WN-007 — CHAT HANDOFF
- REVISE PHASE 2 — WN-007

Phase 0 must confirm the actual attachment is visible/readable, exact files and base SHA, workspace and CHAT_HANDOFF/GIT_PR mode. No branch creation or push test. Phase 1 is read-only review only. Phase 2 delivers the complete report plus changelog; CHAT_HANDOFF is valid and must say NOT COMMITTED / NOT PUSHED / NO PR. Never ask the owner to run Git commands.

## Non-overlap
WN-004 is separate and reads only `protocol.rs` and `service.rs`; do not inspect those files under WN-007. WN-006A Phase 1 is received and Phase 2 remains pending. WN-006B1/B2 and WN-006C are owned by ChatGPT / completed respectively. No source/test/project/script/CI/Firebase/Auth/login/signing/permission/deployment/release/billing or Android/Coconut changes. Android remains FROZEN. Stop after the explicitly commanded phase.
