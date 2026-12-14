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

This assignment is read-only. Do not edit the Rust or C# implementation, tests, dependencies, project configuration or CI. Your only writes are your own report and your own appended changelog entry. Push your assigned branch and open a PR; do not merge.
