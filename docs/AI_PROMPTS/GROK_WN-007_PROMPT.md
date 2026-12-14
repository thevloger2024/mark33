> HISTORICAL / NOT AN ACTIVE ASSIGNMENT (2026-12-15): Grok did not complete this task before its quota ended. This scope is now assigned to Gemini. See AI_TEAM_HUB.md and docs/AI_PROMPTS/README.md. Do not start this historical prompt.

# Grok Task Prompt — WN-007 Local IPC / Security Review

**Paste the Universal Agent Prompt first, then this task prompt.**

You are assigned as **Grok — local IPC transport and security reviewer** for MARK 33.

## Assignment
- Task ID: `WN-007`
- Branch: `agent/grok/wn-007-transport-security-review`
- Only report file you may create/edit: `agent-reviews/grok/WN-007-transport-security-review.md`
- Source files allowed for read-only inspection:
  - `windows/core/src/main.rs`
  - `windows/src/Mark33.Windows.App/Services/BoundedJsonLineReader.cs`
  - `windows/src/Mark33.Windows.App/Services/BoundedJsonBufferWriter.cs`

## Review objective
Perform a threat-focused review of the local WPF-to-Rust child-process IPC boundary:
- Confirm process startup has no shell interpretation or command injection surface.
- Verify stdout carries only protocol frames; stderr is drained separately.
- Compare the Rust request-line bound with the C# response-line and JSON request-buffer bounds.
- Inspect byte-based limits, CRLF allowance, EOF behavior, invalid UTF-8 rejection and oversized line handling.
- Inspect fixed-capacity serialization writer, scratch allowance, written length validation and whether serializer size hints can exceed intended bounds.
- Consider malformed frames, huge payloads, repeated invalid messages, memory pressure and denial-of-service risks.
- Check framing desynchronization, partial line, newline injection, truncated response and unexpected child output.
- Confirm unknown commands fail closed and there is no arbitrary shell or internal network listener in this bounded W0 transport.
- Identify privacy/security implications of diagnostic or exception text.

Do not make recommendations for hidden monitoring, covert access, remote arbitrary shell, permission bypass, unrestricted file access or cloud relay. The product must retain explicit consent and platform security boundaries.

## Required output
Write a report with:
1. Threat model and security boundary.
2. Findings grouped by severity, each with exact location, attacker/trigger capability, reproducible scenario, impact and minimal mitigation.
3. A size/framing/encoding matrix comparing Rust and C# boundaries.
4. DoS/memory exhaustion considerations.
5. Positive controls already present and remaining gaps.
6. Commands/tests actually run; otherwise NOT RUN.

This assignment is read-only. Do not edit the Rust or C# implementation, tests, dependencies, project configuration or CI. Your only writes are your own report and your own appended changelog entry. Use GIT_PR only when genuine write access exists; otherwise deliver the complete report and changelog in CHAT_HANDOFF. The coordinator handles GitHub integration.


## Phase controls and delivery — mandatory

Follow docs/AI_PROMPTS/PHASED_AGENT_WORKFLOW.md and docs/AI_PROMPTS/CHAT_HANDOFF_TEMPLATE.md.

The owner controls phases with these exact commands:
- START PHASE 0 — WN-007
- START PHASE 1 — WN-007
- START PHASE 2 — WN-007 — CHAT HANDOFF
- START NEXT PHASE — WN-007
- REVISE PHASE 2 — WN-007

Use your own task ID in place of WN-007. START NEXT PHASE advances only one phase and only after the previous phase has a complete deliverable. Never auto-advance.

### Phase 0 — readiness/source access only
- Read the mandatory repository rules and identify your workspace type.
- Verify current main SHA and assigned files if accessible. If not, mark SHA UNKNOWN and explain why.
- Choose GIT_PR, CHAT_HANDOFF or SOURCE_REQUEST.
- No branch creation, no push test, no report/source edits, and no repeated git pull/push attempts.
- Push permission is not a condition for starting the review.

### Phase 1 — your assigned review only
- Inspect only the exact source paths named in this task.
- Produce the complete finding matrix/report content as private analysis.
- Do not edit source/tests or start implementation.
- Mark every unrun command/test NOT RUN.

### Phase 2 — complete report delivery
- Deliver the full report at the exact assigned report path and a complete proposed append-only docs/AI_CHANGELOG.md section.
- Use GIT_PR only if you genuinely have a working MARK 33 checkout and your own authorized push access.
- Otherwise use CHAT_HANDOFF: include the complete report and changelog contents in chat or attach the actual files. Label NOT COMMITTED / NOT PUSHED / NO PR.
- Do not ask the owner to run git pull, git push, create a branch, stage files or create a PR. The owner forwards your full output to ChatGPT; the coordinator handles repository integration.

### Phase 3 — report corrections only
- Map every coordinator/owner comment to VERIFIED / POSSIBLE RISK / DISPROVEN / NOT VERIFIED and state what changed.
- Revise only your own report and your own proposed changelog entry.
- Use the same GIT_PR or CHAT_HANDOFF delivery rule. No source implementation.

### Phase 4 and Phase 5
- Phase 4 consolidation is coordinated by ChatGPT and starts only when requested.
- Phase 5 implementation is NOT AUTHORIZED by this review prompt. It needs a new task ID, exact source allowlist, written plan and direct owner approval.

### Hard delivery rule
A push failure must not erase completed work. Switch to CHAT_HANDOFF and return both complete files. Do not give a summary instead of the actual report, do not use ellipses, and do not make the owner solve Git setup. If the source itself is inaccessible, list only the exact missing paths and use SOURCE_REQUEST.

After this phase, stop and wait for the owner's next command.