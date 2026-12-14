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

No source edits, no new WPF tests, no workflow changes. Your only writes are the exact report file and your own appended `docs/AI_CHANGELOG.md` entry. Push the assigned branch and open a PR; do not merge.


## Phase-gated execution — mandatory
Read `PHASED_AGENT_WORKFLOW.md`. Do not start analysis merely because this prompt was pasted.

- **Phase 0:** verify repository/workspace, origin, latest `origin/main` SHA, clean status, your exact branch `agent/claude/wn-005-wpf-lifecycle-review`, and your own fetch/write capability. No file edits.
- **Phase 1:** review only `CoreEngineClient.cs` and `CoreProtocolModels.cs` listed above (read a caller only if essential and list it). Return lifecycle/race matrix and findings. No source/tests edits.
- **Phase 2:** create only `agent-reviews/claude/WN-005-wpf-lifecycle-review.md` and append only your own `docs/AI_CHANGELOG.md` entry; commit, push the assigned branch and open a PR. If you cannot push, hand over the full patch and one complete PowerShell block for the owner's VS Code terminal.
- **Phase 3:** answer coordinator PR comments by editing only your report and own changelog append.
- **Phase 4:** contribute lifecycle risks to the cross-agent findings comparison when asked; no implementation.
- **Phase 5:** implementation is NOT AUTHORIZED by this prompt. Requires a separate WN ticket and direct owner approval.

Wait after each phase. The owner will explicitly say `START PHASE 0 — WN-005`, `START NEXT PHASE — WN-005`, etc. Do not advance yourself.
