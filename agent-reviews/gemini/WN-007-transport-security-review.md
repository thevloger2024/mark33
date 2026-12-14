# MARK 33 — WN-007 Local IPC Transport and Security Review

- **Task ID:** WN-007
- **Reviewer:** Gemini
- **Role:** Local IPC transport and security reviewer
- **Review date/time (Asia/Kolkata):** 2026-12-15 00:56 IST
- **Delivery:** CHAT_HANDOFF; NOT COMMITTED / NOT PUSHED / NO PR by Gemini.
- **Bundle source snapshot:** f43b5a422a69d740ab6060fcca7050bd56907cd9
- **Reviewed files:**
  - windows/core/src/main.rs — blob a1a450308b2868d537d95626722d804cef55b066 (lines 1–11).
  - windows/src/Mark33.Windows.App/Services/BoundedJsonLineReader.cs — blob d250c6efa892804861cc745e261763879cc05de8 (lines 1–118).
  - windows/src/Mark33.Windows.App/Services/BoundedJsonBufferWriter.cs — blob 580579087d60e0599e01fae1808e13555dd78901 (lines 1–79).
- **Out of scope:** windows/core/src/protocol.rs and windows/core/src/service.rs (WN-004); CoreEngineClient.cs (WN-005 / WN-006B2); all Android/Coconut files (FROZEN).
- **Gemini source changes:** NONE.

## 1. Threat Model & Security Boundary

This review covers only the three named files and their local IPC framing, encoding, allocation bounds, and Rust sidecar entry point.

- **Trust boundary:** WPF host to local child process over redirected stdin/stdout, using UTF-8 JSON Lines with a 64 KiB (65,536-byte) payload limit.
- **Inbound threats (child stdout to WPF):** unbounded line reads, CRLF off-by-one errors, lone CR at EOF, invalid or truncated UTF-8, and post-error stream desynchronization.
- **Outbound threats (WPF to child stdin):** oversized JSON payloads, negative Advance/sizeHint arguments, integer overflow in allocation sizing, and uncontrolled buffer growth.
- **Entry-point threats (main.rs):** unsafe Rust, network listeners or shell execution in the entry point, and fatal diagnostics contaminating stdout.
- **Scoped risk:** LOW. Gemini identified no CRITICAL, HIGH, or MEDIUM vulnerability in the three reviewed files. This is not a certification of the complete IPC system; the Rust modules and WPF caller remain outside this review.

## 2. Byte, Framing, Encoding & Capacity Matrix

| Boundary / Case | Location | Observed behavior | Status |
|---|---|---|---|
| Crate-level unsafe prohibition | main.rs:1 | Crate root declares forbid(unsafe_code). | VERIFIED |
| Fatal entry-point error | main.rs:6–10 | Calls service::run(); fatal error is printed with eprintln! and exits with code 2. No stdout write appears in this entry point. | VERIFIED |
| Inbound LF limit | Reader:11, 34, 58–66, 92 | 65,537-byte line buffer permits 65,536 payload bytes followed by LF; LF is excluded from payload length. | VERIFIED |
| Inbound CRLF limit | Reader:34, 58–63, 68–74 | One extra byte permits CR immediately before LF; CR is stripped before decoding. | VERIFIED |
| 65,536 bytes plus CR and non-LF / EOF | Reader:45–53, 80–84, 92–96 | Throws CoreProtocolException when the reserved CR is not followed by LF or the line ends at EOF. | VERIFIED |
| Oversized inbound line | Reader:68–78 | Throws before decoding or allocating the result string once the payload exceeds the limit. | VERIFIED |
| Strict UTF-8 / split multi-byte input | Reader:13–15, 98–105 | UTF8Encoding throws on invalid bytes; a complete line is decoded after fixed 4 KiB stream reads. | VERIFIED |
| Empty line vs EOF | Reader:58–66, 100 | LF/CRLF with no payload returns empty string; empty EOF returns null. Caller-side JSON rejection is outside scope. | Reader behavior VERIFIED; caller handling NOT VERIFIED |
| Unterminated final line at EOF | Reader:45–53 | Empty EOF returns null; non-empty buffered bytes go to DecodeLine; strict decoding rejects truncated UTF-8. | VERIFIED |
| Writer allocation / overflow | Writer:12, 18–27 | Rejects non-positive capacity and uses checked(maximumCapacity + 4096). | VERIFIED |
| GetMemory / GetSpan / Advance | Writer:43–78 | Rejects negative sizeHint/count and writes exceeding fixed array capacity. | VERIFIED |
| WrittenMemory payload limit | Writer:29–41 | Throws CoreProtocolException when JSON payload bytes exceed _maximumCapacity. | VERIFIED |

## 3. Findings by Severity

No CRITICAL, HIGH, or MEDIUM findings were identified in the three reviewed files. Gemini recorded four LOW-severity hardening observations.

### WN7-01 — LOW — Per-call line-buffer allocation

- **Location:** BoundedJsonLineReader.cs:34; XML summary at line 7.
- **Trigger:** child emits many short or empty lines.
- **Behavior:** every ReadLineAsync call allocates a new byte array of MaximumLineBytes + 1 (65,537 bytes), instead of reusing an instance buffer.
- **Impact:** avoidable GC/allocation traffic under high-frequency line floods. Ten thousand empty-line calls produce approximately 655 MB of cumulative transient allocation traffic; this is not peak live memory.
- **Recommendation:** consider a private readonly instance-level line buffer alongside _readBuffer, assuming the reader remains single-consumer and reentrancy rules are documented.

### WN7-02 — LOW — Reader state is not latched as faulted after a framing exception

- **Location:** BoundedJsonLineReader.cs:31–88, 98–105.
- **Trigger:** ReadLineAsync throws CoreProtocolException mid-line (for example, after detecting an oversized frame), and a caller calls ReadLineAsync again on the same reader instance.
- **Behavior:** unread bytes from the rejected frame may remain in the read buffer. A subsequent call resets its local line length and could interpret the remaining tail as a new frame.
- **Impact:** possible framing desynchronization if a caller continues using the same reader after a protocol exception.
- **Recommendation:** latch a faulted flag on protocol failure and fail closed on subsequent reads. Whether the current WPF caller reuses the reader after the exception is NOT VERIFIED here because CoreEngineClient.cs is outside this task's allowlist.

### WN7-03 — LOW (conditional contract question) — Delimiter accounting is outside the writer payload capacity

- **Location:** BoundedJsonBufferWriter.cs:29–40.
- **Trigger described by Gemini:** caller serializes a JSON payload at the exact maximum and separately writes LF or CRLF to child stdin.
- **Behavior:** WrittenMemory validates JSON payload bytes; this writer does not append the line delimiter.
- **Impact described by Gemini:** a boundary-sized frame could exceed a different downstream limit if that limit counts delimiter bytes.
- **Recommendation:** document whether the maximum applies to JSON payload bytes or to the complete framed bytes, and ensure caller and receiver use the same contract.
- **Coordinator qualification:** this is not a confirmed off-by-one defect from the three reviewed files. The reader's 64 KiB content limit also excludes LF/CRLF delimiters. The actual caller delimiter write and Rust-side limit are outside WN-007 scope, so end-to-end delimiter accounting remains NOT VERIFIED and belongs to WN-004.

### WN7-04 — LOW (Informational / future phase) — Fixed writer buffer is retained and is not zeroized

- **Location:** BoundedJsonBufferWriter.cs:26, 39.
- **Trigger described by Gemini:** high-frequency outbound commands in future phases or future use for sensitive pairing/session payloads.
- **Behavior:** each instance allocates maximumCapacity + 4096 bytes (69,632 bytes at a 65,536-byte maximum); the class has no Reset or zeroization API, and written bytes remain in the backing array while the instance is alive.
- **Impact:** negligible for current low-rate W0 diagnostics; may matter before future high-frequency or sensitive-payload use.
- **Recommendation:** before such future use, consider buffer lifecycle/zeroization requirements, a reset policy, or pooling. This is informational, not a current W0 security defect.

## 4. Positive Controls and Explicitly NOT VERIFIED Areas

### Positive controls within the reviewed files

- main.rs has crate-level forbid(unsafe_code).
- The entry point calls service::run(); the fatal error path writes to stderr and exits non-zero. No network-listener, shell-execution, or stdout-writing API appears in main.rs itself.
- The reader uses fixed 4,096-byte stream reads, limits payload length to 64 KiB plus one CRLF allowance, and performs strict UTF-8 decoding.
- The writer uses checked fixed-capacity allocation with a 4,096-byte serializer scratch allowance and enforces the JSON payload bound through WrittenMemory.

### Explicitly NOT VERIFIED (outside WN-007 scope)

- Service dispatch, stdin EOF loop exit, stdout framing/flush, and stderr diagnostics in windows/core/src/service.rs — WN-004.
- Protocol schema parsing, request-ID validation, command allowlisting, and unknown-command rejection in windows/core/src/protocol.rs — WN-004.
- Absence of TCP/UDP listeners or arbitrary shell execution inside those Rust submodules — not established by main.rs alone.
- WPF child-process creation, UseShellExecute=false, stderr draining/redaction, timeouts, cancellation, and process-tree termination in CoreEngineClient.cs — WN-005 / WN-006B2.

## 5. Test Execution & CI Status

- **Local commands/builds/tests:** NOT RUN. Gemini's standalone chat had no rustc, cargo, dotnet, PowerShell, Windows host, or local repository checkout.
- **Latest recorded CI evidence cited by Gemini (run #101 / 49247681021):**
  - Rust formatting: PASS.
  - Rust unit tests: PASS (13 passed, 0 failed).
  - Clippy with -D warnings: FAIL on unused CoreRequest.payload.
  - Rust Release build: NOT RUN.
  - .NET restore / solution Release x64 build: NOT RUN.
  - All 23 WPF/fake-core scenarios: NOT RUN.
  - Physical ASUS ExpertBook P1 smoke test: NOT RUN.
  - Overall W0: NOT VERIFIED.

## 6. Conclusion

Within the three assigned files, the implementation shows bounded IPC buffers, strict UTF-8 decoding, crate-wide unsafe prohibition, and stderr-only fatal entry-point reporting. Gemini recorded WN7-01 through WN7-04 as LOW hardening observations, with WN7-03 dependent on the end-to-end framing contract and WN7-04 primarily relevant to future sensitive-data use. No production defect or full-system security certification is claimed. No source, test, project, script, CI, or Android/Coconut file was modified.

## 7. Gemini Delivery Metadata

- **Task / phase:** WN-007 — Phase 1 complete; Gemini stopped after Phase 1 as instructed.
- **Delivery mode:** CHAT_HANDOFF; NOT COMMITTED / NOT PUSHED / NO PR.
- **Date/time (Asia/Kolkata):** 2026-12-15 00:56 IST.
- **Reviewed bundle snapshot:** f43b5a422a69d740ab6060fcca7050bd56907cd9.
- **Workspace:** owner-attached text bundle; no local clone, GitHub write access, shell, Rust, .NET, or PowerShell runner.
- **Files changed by Gemini:** NONE.
- **Tests:** NOT RUN; static inspection only.
- **Android/Coconut freeze respected:** YES.
- **Phase boundary:** the handoff contained the full report and proposed changelog entry, but Gemini did not start Phase 2. The owner instructed the agent to stop after Phase 1.

## 8. Coordinator Source Reconciliation

The coordinator re-fetched the three assigned files from current main at f35183ce75166da56511b49ce8788c4b52e22cee. All three blob IDs exactly match Gemini's immutable source bundle:

| File | Current main blob | Result |
|---|---|---|
| windows/core/src/main.rs | a1a450308b2868d537d95626722d804cef55b066 | IDENTICAL |
| windows/src/Mark33.Windows.App/Services/BoundedJsonLineReader.cs | d250c6efa892804861cc745e261763879cc05de8 | IDENTICAL |
| windows/src/Mark33.Windows.App/Services/BoundedJsonBufferWriter.cs | 580579087d60e0599e01fae1808e13555dd78901 | IDENTICAL |

This confirms that the three-file static review applies to current source. It does not verify the out-of-scope Rust modules or WPF caller. The coordinator's WN7-03 qualification is recorded above; delimiter behavior remains for the WN-004 protocol/service review.

## 9. Phase and Safety Status

- WN-007 Phase 1: COMPLETE (read-only report handoff received and source-reconciled).
- WN-007 Phase 2: NOT STARTED, per the owner's instruction to stop after Phase 1.
- Local tests/builds: NOT RUN.
- W0: NOT VERIFIED; the recorded Clippy blocker remains unresolved.
- No Windows source, tests, project, script, CI, dependency, authentication, signing, permissions, deployment, release, or billing changes.
- Android/Coconut remains FROZEN and untouched.
