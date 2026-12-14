# Claude Task Prompt — WN-005 WPF Process Lifecycle Review

**Paste the Universal Agent Prompt first, then this task prompt.**

You are assigned as **Claude — WPF process-lifecycle reviewer** for MARK 33.

## Assignment
- Task ID: `WN-005`
- Branch: `agent/claude/wn-005-wpf-lifecycle-review`
- Only report file you may create/edit: `agent-reviews/claude/WN-005-wpf-lifecycle-review.md`
- Source files allowed for read-only inspection:
  - `windows/src/Mark33.Windows.App/Services/CoreEngineClient.cs`
  - `windows/src/Mark33.Windows.App/Services/CoreProtocolModels.cs`

You may read supporting WPF callers only when essential to establish an event/subscription contract; list any additional file read and do not edit it. Do not browse Android-owned files.

## Review objective
Review process startup, supervision, protocol calls and deterministic cleanup. Specifically inspect:
- Executable discovery, working directory, arguments, no-shell child process setup.
- Redirected stdin/stdout/stderr and prevention of deadlocks.
- Health handshake, startup timeout and partial startup failure cleanup.
- Pending request dictionary, request ID uniqueness, correlation and late replies.
- Bounded JSON serialization/writes and write-lock behavior.
- Timeout and caller cancellation semantics.
- Concurrent StartAsync / StopAsync / DisposeAsync and lifecycle-lock ordering.
- stdout EOF, malformed output, child exit races, unexpected termination and pending-request completion.
- stderr draining, diagnostic privacy and exception handling.
- ProcessExited multicast subscribers, one subscriber throwing, event timing and observer isolation.
- Graceful shutdown timeout, process-tree kill behavior and final cleanup/dispose guarantees.

## Review method
For each important path, state the triggering sequence, expected state transition, actual behavior and recovery. Pay special attention to cancellation while waiting for locks, a child that exits between checks, write interruption, stdout closure without process exit, repeated stop/dispose and subscribers that throw.

## Required output
Write a structured report containing:
1. Executive summary and architecture compatibility assessment.
2. Findings by CRITICAL / HIGH / MEDIUM / LOW with exact method/line, concrete sequence, user impact and smallest safe fix.
3. A lifecycle-state matrix for startup, running, unhealthy, unexpected exit, graceful stop, timeout/kill and disposed states.
4. Concurrency/race scenarios and whether current code handles each.
5. Test gaps the WPF fake-core harness should cover.
6. Exact commands/tests actually executed; otherwise NOT RUN.

No source edits, no new WPF tests, no workflow changes. Your only writes are the exact report file and your own appended `docs/AI_CHANGELOG.md` entry. Use GIT_PR only when genuine write access exists; otherwise deliver the complete report and changelog in CHAT_HANDOFF. The coordinator handles GitHub integration.


## Phase controls and delivery — mandatory

Follow docs/AI_PROMPTS/PHASED_AGENT_WORKFLOW.md and docs/AI_PROMPTS/CHAT_HANDOFF_TEMPLATE.md.

The owner controls phases with these exact commands:
- START PHASE 0 — WN-005
- START PHASE 1 — WN-005
- START PHASE 2 — WN-005 — CHAT HANDOFF
- START NEXT PHASE — WN-005
- REVISE PHASE 2 — WN-005

Use your own task ID in place of WN-005. START NEXT PHASE advances only one phase and only after the previous phase has a complete deliverable. Never auto-advance.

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