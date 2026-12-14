# MARK 33 — WN-005 WPF Process Lifecycle Review

- **Task:** WN-005
- **Reviewer:** ChatGPT (GPT-6), coordinator takeover after Claude's local Phase 0 could not validate the current main.
- **Date:** 2026-12-14 (Asia/Kolkata)
- **Review base:** main = 142686fd189ca54b7059ee341066aaa641d2506d (PR #59 merge).
- **Environment:** GitHub connector/API. This is not Claude's /home/claude/mark33 sandbox and not the owner's local VS Code clone. No local shell/Git status is available here. Repository metadata reports default branch main and authenticated connector permission admin=true, push=true; creation of this coordinator branch succeeded.
- **Coordinator branch:** agent/chatgpt/wn-005-claude-review-takeover.
- **Claude's prior local report/commit:** Claude reported local commit 3ed151e on agent/claude/wn-005-wpf-lifecycle-review, based on old e1c70cc. GitHub search found no remote Claude WN-005 branch and no WN-005 review PR. That private local commit is not copied, reset, overwritten or treated as available.
- **Exact WN-005 source scope reviewed:**
  - windows/src/Mark33.Windows.App/Services/CoreEngineClient.cs — blob 4a1496fdb8bba1cb30ae54c379844d6d90e41bfe
  - windows/src/Mark33.Windows.App/Services/CoreProtocolModels.cs — blob 236592bc816e5868af948c1dc3a6c73effec3f93
- **No other Windows source/caller files were read for this review.** Governance, task and plan documents were read as required.

## 1. Executive summary

The current WPF client uses a direct child-process boundary: UseShellExecute=false, redirected standard input/output/error, and ProcessStartInfo.ArgumentList for arguments. Stdout is handled as bounded JSON Lines, stderr is drained separately without persisting raw child text, and request IDs are GUID-based. A pending-request dictionary and a dedicated write semaphore provide concurrent request handling; a lifecycle semaphore serializes Start/Stop/Dispose. Process-exit observer exceptions are isolated, and interrupted writes trigger helper termination to avoid retaining a truncated protocol frame.

No arbitrary shell invocation was identified in the reviewed files. The two protocol model files are simple typed request/response/error containers with explicit JSON property names.

Static review identifies several lifecycle gaps worth hardening. The most direct source/test contradiction is the oversized outbound request path: the existing bounded writer's local validation exception is within the IOException transport-write catch boundary, so a locally rejected request can be treated like a broken pipe and terminate a healthy helper. This behavior was previously checked by the coordinator's cross-file intake audit; the writer and exception declaration were not re-read in this exact WN-005 source scope. Runtime reproduction remains NOT RUN.

The other concerns below are lifecycle race or cleanup risks, not evidence of a customer-reported failure. They need deterministic fake-core scenarios before being called runtime-confirmed defects.

## 2. Findings

### WN5-01 — MEDIUM — Health handshake can report Started after the child has already exited

- **Location:** CoreEngineClient.StartAsync, lines 141–152; process-exit handling at lines 83–117.
- **Trigger sequence:** the child writes a valid successful health response, flushes it, then exits immediately.
- **Expected:** StartAsync should only report Started if the same process generation is still alive immediately after the handshake.
- **Actual source path:** the stdout pump can complete the pending health TCS; StartAsync checks only health.Ok and returns Started. There is no post-response HasExited(process) / process-identity check before returning.
- **Impact:** a very short-lived child can produce a transient false-positive startup result. The Exited event should subsequently notify observers, but the caller may already have received Started.
- **Minimal recommendation:** after the successful health response, confirm that the captured process is still the current _process and has not exited. Add a fake-core mode that emits health and exits immediately; assert startup does not return Started for an already-dead process.
- **Evidence:** static source inspection only; runtime NOT RUN.

### WN5-02 — MEDIUM — New commands are not gated once StopAsync begins

- **Location:** StopAsync / StopCoreAsync, lines 302–340; SendCommandAsync, lines 180–223.
- **Trigger sequence:** caller A enters StopAsync and obtains _lifecycleLock; StopCoreAsync sends the shutdown request. Caller B concurrently calls SendCommandAsync. SendCommandAsync does not consult a stopping state or acquire the lifecycle gate, so it can register a new pending request while shutdown is in progress.
- **Expected:** once shutdown has begun, either reject new user commands or define and enforce a drain/order policy for already-accepted work.
- **Actual source path:** the lifecycle semaphore only serializes lifecycle methods; SendCommandAsync remains callable during StopCoreAsync. Both shutdown and ordinary requests share the write semaphore, so scheduling determines whether the ordinary request is written before shutdown, queued behind it, or races process exit.
- **Impact:** a request accepted during teardown can fail unpredictably, be written after the shutdown frame, or remain pending until process exit/timeout. This is a concurrency-contract ambiguity, not evidence that the current Rust core executes commands after shutdown.
- **Minimal recommendation:** add an explicit lifecycle admission state (Running / Stopping) or equivalent generation-aware gate. Stop should stop admitting new application commands and either drain or fail existing work before writing shutdown. Avoid simply acquiring _lifecycleLock inside SendCommandAsync, which would deadlock StopCoreAsync's own shutdown call.
- **Evidence:** static source inspection only; runtime NOT RUN.

### WN5-03 — MEDIUM — Local oversized-request validation is caught as an IPC transport failure

- **Location:** SendCommandAsync, request buffer creation/use at lines 214–220 and transport catch at lines 227–270.
- **Trigger sequence:** a serialized request exceeds the local bounded writer's capacity; accessing its completed bytes throws the local protocol-size exception from inside the inner write try.
- **Expected:** reject the one request before writing, remove only its pending entry and leave a healthy helper available for the next small request.
- **Actual cross-file audit:** the coordinator's earlier intake verified that the bounded writer's exception is a CoreProtocolException derived from IOException. The catch at lines 257–270 treats that local validation exception like an input-channel write failure, calls TerminateAfterIncompleteWriteAsync, and fails every pending request. The source/test expectation in OversizedRequestAsync is that a later command succeeds.
- **Impact:** an oversized local request can terminate the helper and interrupt unrelated in-flight requests even though no partial frame was written. This is the confirmed static source/test contradiction already recorded in the coordinator intake; its runtime effect is still NOT RUN.
- **Minimal recommendation:** separate serialization/bounds validation from the actual stream-write exception boundary. Local request validation should not enter the partial-write termination path. Retain helper termination for errors/cancellation after a frame write has actually begun.
- **Scope note:** the bounded writer and exception declaration were not re-read as part of this WN-005 two-file assignment; this point references the earlier coordinator cross-file audit, not a new read outside the allowlist.
- **Evidence:** static cross-file source review; runtime NOT RUN.

### WN5-04 — LOW — Dispose marks the client disposed even when process cleanup throws

- **Location:** DisposeAsync, lines 644–667; possible process-kill exception path in StopCoreAsync, lines 370–397.
- **Trigger sequence:** StopCoreAsync cannot kill a still-running process and throws its IOException before clearing _process / disposing the Process object. DisposeAsync catches that failure but writes _disposed = 1 in its finally block.
- **Expected:** disposal should either complete cleanup or preserve an explicit retryable cleanup-failed state.
- **Actual source path:** the disposed flag is set unconditionally after the stop attempt, including when failure is retained for rethrow. A later DisposeAsync call sees _disposed != 0 and returns without retrying StopCoreAsync.
- **Impact:** a failed termination can leave the helper/process handle retained while subsequent DisposeAsync calls are no-ops. StopAsync does not itself check the disposed flag, but callers commonly rely on disposal as the terminal cleanup operation.
- **Minimal recommendation:** distinguish DisposeRequested from DisposeCompleted, or permit cleanup retry after failure; do not mark disposal fully complete until the child and stream tasks are known to be stopped or a documented unrecoverable cleanup state is surfaced.
- **Evidence:** static source inspection only; runtime NOT RUN.

### WN5-05 — LOW / POSSIBLE RISK — Stop timeout is not a single end-to-end deadline

- **Location:** StopCoreAsync, lines 324–410; IgnoreFailureAsync, lines 627–642.
- **Trigger sequence:** caller supplies StopAsync timeout T; shutdown acknowledgement can consume up to min(T, 2 seconds), process exit wait can consume another T, process-tree kill can consume up to five seconds, and stdout/stderr drain waits can each consume up to two seconds.
- **Expected:** if the public timeout is intended as an overall stop deadline, total elapsed time should be governed by one deadline with an explicit additional hard-kill ceiling.
- **Actual source path:** separate relative timers are created for shutdown request, process wait, kill wait and each stream task. IgnoreFailureAsync swallows a stream-task timeout and cleanup continues.
- **Impact:** observed StopAsync duration may exceed the timeout argument. The current forced-shutdown test allows under six seconds for its 200 ms case, but it does not prove a strict end-to-end timeout contract for every teardown path.
- **Minimal recommendation:** clarify/document whether timeout means graceful-exit grace or total deadline. If total, calculate remaining time from a single deadline and report any drain task that survives the final bound rather than silently dropping its reference.
- **Evidence:** static timing-path review only; NOT RUN.

## 3. Lifecycle-state matrix

| State / transition | Current mechanism | Static assessment |
|---|---|---|
| Stopped → Starting | StartAsync takes lifecycle semaphore, resolves executable, starts child and begins stdout/stderr pumps. | Serialized for Start/Stop/Dispose. |
| Starting → Healthy / Running | Four-second health request; successful Ok returns Started. | Missing explicit same-process-alive check after health response (WN5-01). |
| Starting → Unhealthy | Timeout, IO, invalid operation or JSON failure leads to StopCoreAsync and a failed result. | Fail-closed startup; cleanup can itself throw. |
| Running → command | GUID request ID, pending TCS, bounded serialization, write semaphore, linked timeout/caller token. | Good correlation design; oversized validation catch boundary needs correction (WN5-03). |
| Running → unexpected exit | Exited event and stdout pump fail pending requests; each subscriber is isolated. | Good positive control. |
| Running → Stopping | StopAsync owns lifecycle semaphore and sends shutdown through SendCommandAsync. | Concurrent application commands are not excluded by lifecycle lock (WN5-02). |
| Stopping → graceful exit | stdin closes and WaitForExitAsync uses a relative timeout. | Good graceful path; timeout is not a single total deadline (WN5-05). |
| Stopping → force kill | Kill(entireProcessTree:true), then wait up to five seconds. | Failures are surfaced; Dispose's unconditional terminal flag can prevent a later Dispose retry (WN5-04). |
| Disposed | Stop is attempted; disposed flag written in finally. Start/Send reject after disposal. | Successful cleanup is terminal; failed cleanup is not retryable through repeated DisposeAsync. |

## 4. Concurrency and race review

| Scenario | Current handling | Result |
|---|---|---|
| Two StartAsync calls at once | Both serialize on lifecycle semaphore; second sees existing live process. | Controlled and represented by a concurrent-start test. |
| StopAsync races StartAsync | Lifecycle semaphore serializes them. | Controlled. |
| DisposeAsync races StartAsync / StopAsync | Lifecycle semaphore serializes lifecycle calls. | Controlled except cleanup failure latch (WN5-04). |
| Cancellation while StartAsync waits lifecycle lock | WaitAsync uses caller token. | Caller can cancel before acquiring lock without mutating process state. |
| Caller cancels StopAsync | StopAsync still waits for lifecycle lock with None; shutdown request observes caller token; cleanup then closes stdin and waits/kills. | Positive cleanup design. |
| Cancellation/timeout while waiting write lock | Linked token cancels WaitAsync; no frame has begun, so helper is not killed. | Sensible. |
| Cancellation during frame write | Partial-frame path kills helper, fails other pending requests. | Sensible fail-closed framing behavior. |
| Child exits while requests are pending | Exited event calls FailPending; stdout pump also fails pending on terminal output. | Covered in part by unexpected-exit test. |
| Child exits just after valid health reply | StartAsync returns on health.Ok without a post-handshake alive check. | Possible false-positive startup (WN5-01). |
| SendCommandAsync races StopAsync | SendCommandAsync does not participate in a stop-admission state. | Possible reorder/failure of commands during teardown (WN5-02). |
| Old-process exit notification arrives during a rapid restart | ProcessExited callback and stdout-pump finalizer call the instance-wide FailPending dictionary; entries are not tagged with process generation. | POSSIBLE RISK: stale old-generation callback could fail new-generation requests if it runs after restart. No deterministic reproduction was run; consider per-process generation-scoped pending sets and a race test. |
| One ProcessExited subscriber throws | Each delegate invocation is try/catch isolated. | Explicitly handled. |

## 5. Test coverage recommendations

The existing W0 harness already exercises concurrent StartAsync, cancelled StopAsync, outstanding requests on unexpected exit, subscriber exceptions, stdout EOF, stderr pressure, timeout recovery, oversized outbound request, blocked writes and forced shutdown.

Add targeted scenarios only through a separately approved test task:
1. Health-then-exit: fake core sends a valid health response, flushes and exits before StartAsync returns; assert the result does not report a dead process as started.
2. Send-vs-stop race: coordinate a normal request and StopAsync with barriers; assert the chosen admission/drain policy and verify no command is silently written after shutdown.
3. Dispose kill-failure: use a controlled process abstraction or injectable termination seam to force Kill failure while the process remains alive; assert cleanup failure is reported and a retry remains possible.
4. Stop deadline: assert elapsed time against the documented total/grace semantics and ensure stdout/stderr pumps are not abandoned silently.
5. Restart generation isolation: exit process A, start process B, then release A's delayed exit/stream callback; assert it cannot fail B's pending request.
6. Oversize request recovery: preserve the intended assertion that the same healthy helper accepts a small request after a local size rejection. Run it only after the source catch-boundary correction is separately authorized.

## 6. CoreProtocolModels review

CoreProtocolModels.cs is limited to:
- CoreRequest: request ID, command and opaque payload serialized with explicit JSON property names;
- CoreResponse: nullable request ID, success flag, optional JsonElement data and optional error;
- CoreError: code/message defaults;
- CoreStartResult: Started/message.

No lifecycle state, custom converter, process handle or synchronization behavior is implemented in this models file. No independent defect was identified in the reviewed model declarations.

## 7. Positive controls and architecture compatibility

- Direct executable invocation with UseShellExecute=false; arguments use ArgumentList, not shell string concatenation.
- stdin/stdout/stderr are redirected and created without a console window.
- stdout frames are read by the bounded JSONL reader; stderr is separately drained in 4 KiB chunks and raw text is not persisted or displayed.
- Request IDs are generated as GUIDs; responses are routed only to matching pending IDs.
- Request serialization is bounded; write operations are serialized; cancellation during a potentially partial frame terminates the helper.
- A response for a removed/timed-out request ID is ignored.
- Exit observers are individually isolated; diagnostic output logs exception type only.
- Startup, Stop and Dispose are serialized through the lifecycle semaphore.
- No architecture rewrite is recommended. Preserve the existing WPF host + Rust child-process boundary.

## 8. Commands and tests

- GitHub connector/API file reads for required governance/prompt/plan documents and the two exact assigned source files.
- GitHub branch/PR search, repository permission/profile lookup and dedicated coordinator-branch creation.
- Local shell/Git commands: NOT RUN — no local checkout/terminal is available in this execution environment.
- Rust/.NET builds, PowerShell verification and WPF fake-core runtime scenarios: NOT RUN.
- Runtime reproduction of findings: NOT RUN.
- Android/Coconut freeze respected: YES.
- No Android, Firebase/Auth/login, signing, permissions, CI YAML, dependency, Windows source, test, project or verification-script files were modified.

## 9. Final recommendation

Treat WN5-01 through WN5-03 as the highest-value correctness items to validate with deterministic tests. WN5-04 and WN5-05 are cleanup/deadline hardening. The old-generation callback observation remains a possible race until reproduced. Do not implement any of these under WN-005; the ticket is review-only. Any fix requires a new WN task, exact file allowlist, plan entry, direct owner approval, tests and rollback criteria.
