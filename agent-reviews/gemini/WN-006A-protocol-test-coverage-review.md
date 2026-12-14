# MARK 33 — WN-006A Protocol and Framing Test-Coverage Addendum

- **Task ID:** `WN-006A`
- **Role:** Protocol, framing, and negative-path regression-test reviewer (supplemental QA addendum to merged `WN-006`)
- **Reviewer:** Gemini
- **Review Date/Time (Asia/Kolkata):** 2026-12-15 00:45 IST
- **Delivery Mode:** `CHAT_HANDOFF` (`NOT COMMITTED / NOT PUSHED / NO PR`; target branch in `GIT_PR` mode only: `agent/gemini/wn-006a-protocol-test-coverage`)
- **Repository:** `thevloger2024/mark33`
- **Base `main` SHA:** `92ca9c15866c1b8781c6c68d6d12a665f2992ccb`
- **Mandatory Read Order Confirmed:** `AI_TEAM_HUB.md` (`3d5fbc8d3af8f02671ab11decca3264f304c6857`), `AGENTS.md` (`22a2eca8822c9d18425806ef6e421e32053c6d7d`), `PROJECT_SAFETY_RULES.md` (`39dd9b57014c6deaa6a7f65101fe3246a27f1236`), `docs/AI_OWNERSHIP.md` (`ac25f9323c990be379ffc80e0689033feb9d6ee6`), `docs/QUALITY_GATES.md` (`ac430c94319b209a015ea519c9a85d6f9bb81fa1`), `docs/WINDOWS_IMPLEMENTATION_PLAN.md` (`e66daf19ce4c1366d0973dd2798cc558d98fe199`), `docs/AI_PROMPTS/PHASED_AGENT_WORKFLOW.md` (`49d283c5ebb20e8c79cd5051ce52c6bb3fe507e9`), `docs/AI_PROMPTS/UNIVERSAL_AGENT_PROMPT.md` (`015e7128b708798a93546a6bb1c15bd11f236a7a`), `docs/AI_PROMPTS/CHAT_HANDOFF_TEMPLATE.md` (`9dec4907297d3ec323cc6a64582599b26e99e4ca`), `docs/AI_PROMPTS/GEMINI_WN-006A_PROMPT.md` (`cfb457aee17b434baf8c7e02fa303f8c7c9bbbef`), and `windows/README.md` (`5c3795e21a48a1a88f00864d8c99e71b9071e089`).
- **Exact Files Reviewed (Read-Only Scope):**
  - `windows/tests/Mark33.Windows.Tests/Program.cs` — blob `f2a7f25c2aad218afb2866164af4f5ec1e88b56d` (lines 1–693; scenarios 1–6, 10–11, 14, 17–20, and 22, plus `ChunkedReadStream` and `FakeCore`)
  - `agent-reviews/chatgpt/WN-006-w0-test-coverage-review.md` — blob `bec9d09620392e58825c1a63be7d0ab7db922691` (merged PR `#60` baseline report, recommendation `QA-06`)
- **Writes / Implementation Performed:** None. This deliverable is a read-only QA review report proposed via `CHAT_HANDOFF`.

## 1. Executive Summary & Confidence

This addendum independently validates the protocol, framing, and negative-path regression scenarios in `windows/tests/Mark33.Windows.Tests/Program.cs` against recommendation **QA-06** of the merged `WN-006` baseline audit (`agent-reviews/chatgpt/WN-006-w0-test-coverage-review.md`, PR `#60`).

- **Confidence:** **High** for static test-coverage verification (every reviewed scenario registration, assertion block, `ChunkedReadStream` helper, and `FakeCore.RunAsync` branch in `Program.cs` was inspected line-by-line against the `92ca9c15866c1b8781c6c68d6d12a665f2992ccb` snapshot). **Not verified** for runtime execution because no local `.NET 10` / `Rust` / `PowerShell` runner is available in this environment and W0 CI remains blocked at the Rust Clippy gate.
- **Scope Discipline:** No product defect is claimed or inferred from this test-only review. Scenarios 7–9, 12–13, and 21 (`WN-006B1`/`WN-006B2`, `QA-01`…`QA-03`), runner watchdog/denominator/blocked-write/script checks (`WN-006C`, `QA-04`…`QA-05`), and Rust core source files (`WN-004`) were excluded from this audit.
- **Primary Result:** **QA-06 is VERIFIED.** All malformed JSON, invalid UTF-8, oversized child response, and stdout-EOF fault injections in `FakeCore.RunAsync` (`Program.cs:598–655`) are gated on `command == "health"` during `StartAsync()`. In addition, the malformed/invalid-UTF-8/oversized fake modes self-exit (`return 11`/`12`/`13`) immediately after writing the invalid frame, so `!client.IsRunning` does not independently prove that the supervisor terminates a living helper on a bad frame. Four `LOW`-severity framing/boundary test-coverage gaps (`WN6A-GAP-01` through `WN6A-GAP-04`) are also documented below.

## 2. Scenario-by-Scenario Coverage Matrix (`WN-006A` Scope)

| # | Registration & Method (`Program.cs`) | Driver / Fake-Core Mode | Assertions & Coverage Assessment |
|---:|---|---|---|
| 1 | Line 18 — `MultipleFramesAsync` (lines 68–75) | `ChunkedReadStream` (lines 538–577) over `"one\ntwo\n"` with 2-byte max chunks | Asserts `"one"`, `"two"`, and `null` at EOF. Confirms buffered-byte retention across split stream reads. |
| 2 | Line 19 — `CrLfAndEofAsync` (lines 77–84) | `ChunkedReadStream` over `"first\r\nlast"` with 1-byte chunks | Asserts `\r\n` stripping (`"first"`), preservation of an unterminated final line at EOF (`"last"`), and `null` on the subsequent read. |
| 3 | Line 20 — `SplitUtf8Async` (lines 86–91) | `ChunkedReadStream` over `"coconut-🌴\n"` with 1-byte chunks | Splits the 4-byte UTF-8 sequence for `🌴` (`F0 9F 8C B4`) across 1-byte reads and asserts exact decoded output. |
| 4 | Line 21 — `InvalidUtf8Async` (lines 93–100) | `MemoryStream` containing `[0xC3, 0x28, 0x0A]` | Asserts `CoreProtocolException` is thrown when an invalid multi-byte UTF-8 continuation byte is encountered. |
| 5 | Line 22 — `OversizedFrameAsync` (lines 102–110) | `ChunkedReadStream` over `MaximumLineBytes + 1` `'x'` bytes (no `\n`), 127-byte chunks | Asserts `CoreProtocolException` is thrown while reading before any newline delimiter arrives. |
| 6 | Line 23 — `MaximumFrameAsync` (lines 112–120) | `ChunkedReadStream` over `MaximumLineBytes` `'a'` bytes + `'\n'`, 997-byte chunks | Asserts `line?.Length == BoundedJsonLineReader.MaximumLineBytes` at the exact upper bound with LF. |
| 10 | Line 27 — `OversizedRequestAsync` (lines 176–195) | `FakeCore` `"normal"` mode (lines 583, 673–681) | Sends `MaximumLineBytes + 1024` `'z'` chars, expects `CoreProtocolException` before pipe write, then sends `"after-reject"` and asserts `response.Ok` and echoed command name. |
| 11 | Line 28 — `ChildExitProcessAsync` (lines 197–203) | `FakeCore` `"exit"` mode (lines 645–648) | Helper exits immediately with code `14` on `"health"` without writing stdout; asserts `!result.Started` and `!client.IsRunning`. |
| 14 | Line 31 — `StdoutEofProcessAsync` (lines 293–303) | `FakeCore` `"close-output"` mode (lines 650–655) | Helper disposes `Console.OpenStandardOutput()` on `"health"` and waits infinitely (`Task.Delay(Timeout.InfiniteTimeSpan)`); asserts `!result.Started`, `!client.IsRunning`, and `timer.Elapsed < 5s`. |
| 17 | Line 34 — `MalformedProcessAsync` (lines 395–401) | `FakeCore` `"malformed"` mode (lines 598–603) | Helper writes `"{not-json}\n"`, flushes, and exits (`return 11`) on `"health"`; asserts `!result.Started` and `!client.IsRunning`. |
| 18 | Line 35 — `InvalidUtf8ProcessAsync` (lines 403–409) | `FakeCore` `"invalid-utf8"` mode (lines 605–610) | Helper writes `[0xFF, 0x0A]`, flushes, and exits (`return 12`) on `"health"`; asserts `!result.Started` and `!client.IsRunning`. |
| 19 | Line 36 — `OversizedProcessAsync` (lines 411–417) | `FakeCore` `"oversized"` mode (lines 612–620) | Helper writes `MaximumLineBytes + 1` `'x'` bytes + `0x0A`, flushes, and exits (`return 13`) on `"health"`; asserts `!result.Started` and `!client.IsRunning`. |
| 20 | Line 37 — `StderrFloodAsync` (lines 419–425) | `FakeCore` `"stderr-flood"` mode (lines 637–643) | Helper writes 1 MiB (`1024 * 1024` bytes) of `'e'` to stderr and flushes during `"health"`; asserts `result.Started` and clean `StopAsync`. |
| 22 | Line 39 — `ForcedShutdownAsync` (lines 492–504) | `FakeCore` `"ignore-shutdown"` mode (lines 667–671) | Helper sleeps infinitely on `"shutdown"`; calls `StopAsync(200ms)` and asserts `timer.Elapsed < 6s` and `!client.IsRunning`. |

## 3. Classification of `QA-06`

- **Classification:** **VERIFIED** (confirmed test-coverage gap in `windows/tests/Mark33.Windows.Tests/Program.cs`; not a proven production defect).
- **Source Evidence:**
  1. **Startup-only trigger gating (`Program.cs:598–655`):** In `FakeCore.RunAsync`, every child-side framing/EOF fault injection checks `command == "health"`:
     - `"malformed"` (`Program.cs:598–603`)
     - `"invalid-utf8"` (`Program.cs:605–610`)
     - `"oversized"` (`Program.cs:612–620`)
     - `"close-output"` (`Program.cs:650–655`)
     Because `CoreEngineClient.StartAsync()` performs the `"health"` handshake before returning `Started = true`, Scenarios 14 (`Program.cs:293–303`) and 17–19 (`Program.cs:395–417`) exercise only startup rejection (`Assert(!result.Started, ...)`).
  2. **Voluntary child exit in bad-frame modes (`Program.cs:602`, `609`, `619`):** Unlike `"close-output"` (`Program.cs:653`), which calls `await Task.Delay(Timeout.InfiniteTimeSpan)` so the test proves the supervisor actively terminates a living helper, `"malformed"`, `"invalid-utf8"`, and `"oversized"` return exit codes `11`, `12`, and `13` immediately after flushing stdout. As a result, `Assert(!client.IsRunning, ...)` (`Program.cs:400`, `408`, `416`) can succeed due to voluntary child exit rather than supervisor process-tree termination.
  3. **Missing post-startup in-flight command assertions:** No scenario in `Program.cs` completes `StartAsync()`, issues one or more in-flight `SendCommandAsync` calls, and then injects malformed JSON, invalid UTF-8, an oversized response line, or unexpected stdout EOF while asserting prompt pending-request failure, helper termination, and `client.ProcessExited` notification delivery.
  4. **Duplicate/unknown request-ID framing boundary:** Marked **NOT VERIFIED / DEFERRED** in this addendum because `CoreEngineClient.cs` and `docs/SHARED_PROTOCOL.md` are outside `WN-006A`'s read-only scope, and `GEMINI_WN-006A_PROMPT.md` prohibits assuming duplicate/unknown request-ID behavior unless defined by the protocol contract.

## 4. Additional Protocol / Framing Test Gaps Directly Supported by `Program.cs`

The following items are strictly **test-coverage gaps** (`LOW` severity) directly evidenced in `Program.cs`, not confirmed product defects:

1. **`WN6A-GAP-01` (`LOW`) — Exact `MaximumLineBytes` + `CRLF` and `MaximumLineBytes` unterminated EOF boundary:**
   - **Location:** `Program.cs:77–84` (`CrLfAndEofAsync`) and `Program.cs:112–120` (`MaximumFrameAsync`).
   - **Evidence:** `MaximumFrameAsync` tests `MaximumLineBytes` bytes terminated only by `\n` (`LF`), whereas `CrLfAndEofAsync` tests `\r\n` (`CRLF`) and unterminated EOF only on short 5-byte strings (`"first\r\nlast"`). Neither test exercises `MaximumLineBytes` bytes followed by `\r\n` (`MaximumLineBytes + 2` raw bytes) or a `MaximumLineBytes` unterminated final frame at EOF.
   - **Impact:** Off-by-one regressions in `\r` stripping or EOF buffer flushing at the exact 64 KiB boundary could go undetected by the reader unit tests.
2. **`WN6A-GAP-02` (`LOW`) — Empty response line (`"\n"` / `"\r\n"`) framing case:**
   - **Location:** `Program.cs:68–84` (`MultipleFramesAsync`, `CrLfAndEofAsync`).
   - **Evidence:** All reader unit tests supply non-empty lines (`"one"`, `"two"`, `"first"`, `"last"`). Although `windows/README.md` specifies that empty response lines must fail pending requests rather than hang, no scenario feeds `"\n"` or `"\r\n"` to `BoundedJsonLineReader` or verifies child failure on an empty stdout line.
   - **Impact:** Handling of blank stdout lines (whether rejected by the reader or treated as malformed JSON by the client) is not directly pinned in `Program.cs`.
3. **`WN6A-GAP-03` (`LOW`) — Exact `MaximumLineBytes` vs. `MaximumLineBytes + 1` serialized UTF-8 byte boundary in Scenario 10:**
   - **Location:** `Program.cs:176–195` (`OversizedRequestAsync`, line 182).
   - **Evidence:** Scenario 10 constructs `new string('z', BoundedJsonLineReader.MaximumLineBytes + 1024)` (1 KiB above the limit, ASCII-only). It does not test an outbound JSON frame at exactly `MaximumLineBytes` UTF-8 bytes (accepted) versus `MaximumLineBytes + 1` UTF-8 bytes (rejected), nor multi-byte UTF-8 characters where UTF-8 byte length exceeds UTF-16 character length.
   - **Impact:** A character-count vs. byte-count discrepancy or small JSON-wrapper overhead miscalculation near the 64 KiB limit would not be caught by a `+ 1024` ASCII payload.
4. **`WN6A-GAP-04` (`LOW`) — Post-startup `stderr` flood interleaved with active commands:**
   - **Location:** `Program.cs:419–425` (`StderrFloodAsync`) and `Program.cs:637–643` (`FakeCore` `"stderr-flood"`).
   - **Evidence:** The 1 MiB stderr flood runs only once during `command == "health"`, followed immediately by `StopAsync`. Sustained stderr output during active post-startup `SendCommandAsync` round-trips is not exercised.
   - **Impact:** Pipe-draining contention during active request/response traffic is less directly exercised than startup draining.

## 5. Minimal Proposed Test Design & Expected Assertions (Design Only — Not Implemented)

No source or test code was modified in this phase. If a separate owner-approved implementation ticket is opened later, the following minimal additions to `Program.cs` would close `QA-06` and `WN6A-GAP-01`…`04`:

1. **Mid-Session Bad-Frame & EOF Fake-Core Modes (`Program.cs:579–691`):**
   - Add modes `"mid-malformed"`, `"mid-invalid-utf8"`, `"mid-oversized"`, and `"mid-close-output"` that respond normally to `command == "health"`, then trigger on a subsequent command (for example, `command == "emit-bad-frame"`).
   - After writing the invalid frame or disposing `output`, keep the fake child alive via `await Task.Delay(Timeout.InfiniteTimeSpan)` (matching `"close-output"` at line 653) so the test proves the supervisor actively terminates a live misbehaving child.
2. **Mid-Session Framing/EOF Regression Scenario:**
   - Start `CoreEngineClient` (`await client.StartAsync()`) and assert `start.Started`.
   - Subscribe to `client.ProcessExited` and record notification count and message.
   - Issue an in-flight `SendCommandAsync("emit-bad-frame", new { }, TimeSpan.FromSeconds(5))` (and optionally a second concurrent request).
   - Assert prompt failure well before the 5-second command deadline with `CoreProtocolException` (malformed JSON, invalid UTF-8, or oversized line) or `IOException` (unexpected stdout EOF).
   - Assert `!client.IsRunning` within a bounded window (`< 5s`) and assert `ProcessExited` fired once.
3. **Reader & Outbound Boundary Additions (`Program.cs:68–120`, `176–195`):**
   - Add `MaximumLineBytes` + `"\r\n"` and empty-line (`"\n"`) cases to the `BoundedJsonLineReader` unit tests.
   - Add an exact `MaximumLineBytes` (accepted) vs. `MaximumLineBytes + 1` (rejected) UTF-8 byte boundary check (including multi-byte UTF-8) in `OversizedRequestAsync`.

## 6. Test Evidence & CI Status

- **Commands / Builds / Tests Actually Run:** **NOT RUN** — this standalone chat environment has no local `.NET 10` SDK, `Rust` toolchain, `PowerShell` runner, or Windows host.
- **Latest Recorded CI Evidence (`docs/WINDOWS_IMPLEMENTATION_PLAN.md` & `agent-reviews/chatgpt/WN-006-w0-test-coverage-review.md` §6, GitHub Actions run `#101` / `49247681021`):**
  - Linux & Windows Rust formatting (`cargo fmt --all -- --check`): **PASS**
  - Linux & Windows Rust unit tests: **PASS** (13 passed, 0 failed)
  - Linux & Windows Clippy (`-D warnings`): **FAIL** on unused `CoreRequest.payload`
  - Rust Release build: **NOT RUN**
  - `.NET` restore / solution Release x64 build: **NOT RUN**
  - All 23 fake-core/WPF scenarios (including all `WN-006A` scenarios): **NOT RUN**
  - Physical ASUS ExpertBook P1 smoke test: **NOT RUN**
  - **Overall W0 Status:** **NOT VERIFIED**

## 7. Conclusion

`QA-06` is **VERIFIED** as a genuine test-coverage gap in `Program.cs`, accompanied by four `LOW`-severity protocol/framing boundary coverage gaps (`WN6A-GAP-01` through `WN6A-GAP-04`). None of these findings is a confirmed production defect, and no source, test, project, script, CI, or Android/Coconut file was modified. Any test implementation requires a separate owner-approved task after W0 verification gates are addressed.
