# Gemini Task Prompt — WN-004 Rust Core / IPC Review

**Paste the Universal Agent Prompt first, then this task prompt.**

You are assigned as **Gemini — Rust core and IPC reviewer** for MARK 33.

## Assignment
- Task ID: `WN-004`
- Branch: `agent/gemini/wn-004-rust-ipc-review`
- Only report file you may create/edit: `agent-reviews/gemini/WN-004-rust-ipc-review.md`
- Source files allowed for read-only inspection:
  - `windows/core/src/protocol.rs`
  - `windows/core/src/service.rs`
- You may also read the relevant protocol description and test output referenced by the current Hub. Do not read or edit Android files.

## Review objective
Perform a careful Rust review of request parsing, command dispatch and JSON Lines service behavior. Inspect:
- 64 KiB request byte cap and the interaction between parser and bounded line reader.
- UTF-8 validation, CRLF handling, empty lines, final lines without newline and EOF behavior.
- Request ID and command validation, byte-vs-character lengths, unknown JSON fields and unknown commands.
- Serde defaults, payload shape and how request payload is handled during dispatch.
- JSON response framing, newline termination, flush behavior and stdout/stderr separation.
- Shutdown acknowledgement, loop exit and I/O error handling.
- Unit-test coverage and any edge cases not directly tested.

## Specific current CI context
Run [49236839244](https://github.com/thevloger2024/mark33/actions/runs/49236839244) shows Rust formatting passed and 13 Rust unit tests passed. Clippy then failed because `CoreRequest.payload` at `windows/core/src/protocol.rs:13` is not read; `-D warnings` promotes this warning to an error. Do not suppress the warning or change code. Determine whether the field should be deliberately consumed, explicitly marked for intentional non-use, or whether a later approved implementation should use it; give options and compatibility implications as review recommendations only.

## Required output
Write a precise report with:
1. Executive summary and overall risk.
2. Findings by severity, each with line/function, exact scenario, impact and minimal recommendation.
3. Parser/framing boundary matrix covering normal, malformed, empty, oversized, invalid UTF-8, CRLF, EOF and unknown command.
4. Review of current test coverage and missing tests.
5. A dedicated Clippy finding for the unused payload field, or explicitly state why it is not a defect if your analysis supports that.
6. Exact commands/tests you actually ran; otherwise say NOT RUN.

Do not edit Rust source or test files. Do not edit WPF, workflow, shared or Android files. Only create the report and append your own changelog entry. Push your assigned branch and open a PR according to the universal prompt.
