# WN-019 — end-to-end SHA-256 verification for USB file transfer

Owner: MARK 33 project owner
Coordinator / implementer: ChatGPT (GPT-6)
Repository: thevloger2024/mark33
Branch: agent/chatgpt/wn-019-phone-file-transfer-integrity-2026-12-15
Base: agent/chatgpt/wn-018-exact-tool-manifest-verification-2026-12-15
Platform: Windows Companion only. Android/Coconut remains FROZEN.

## Goal

Make existing fixed Downloads file transfers prove end-to-end byte integrity. ADB success and file size alone are insufficient evidence that copied bytes match the original.

## Exact implementation

- Add PhoneFileTransferIntegrityPolicy as a pure parser/comparison helper. Accept one Toybox sha256sum output row only: 64 hexadecimal digest characters, whitespace separator, and the exact expected remote path (including an optional conventional * binary marker).
- Reject empty/multi-line output, malformed/truncated digests, wrong remote path and unexpected trailing content.
- PC to phone: compute source SHA-256; push only to MARK 33's unique hidden staging path; query its hash with fixed arguments shell sha256sum followed by that generated staging path; compare before the existing mv -n no-overwrite promotion. Recheck local source hash so a file modified during transfer cannot be reported verified.
- Phone to PC: query fixed remote file SHA-256 at the already validated /sdcard/Download safe filename; pull into the existing unique local temporary path; compare local temp hash with the phone digest before the existing no-overwrite destination move.
- Missing, unsupported, malformed or mismatched digest fails closed. Preserve 512 MiB bounds, type/path checks, existing cleanup and no-overwrite semantics.

## Five deterministic tests

1. Parse exact Toybox checksum output with expected remote path.
2. Parse standard binary-marker checksum output.
3. Reject path mismatch and compare digests case-insensitively.
4. Reject malformed, truncated and separator-free hash rows.
5. Reject empty and multi-row output.

Tests must be pure and must not run ADB, scrcpy, shell commands or access a real phone.

## Exact ten-file allowlist

1. windows/src/Mark33.Windows.App/Services/PhoneFileTransferIntegrityPolicy.cs (new)
2. windows/src/Mark33.Windows.App/Services/PhoneToolService.cs
3. windows/tests/Mark33.Windows.Tests/PhoneFileTransferIntegrityPolicyTests.cs (new)
4. windows/tests/Mark33.Windows.Tests/Program.cs
5. windows/README.md
6. docs/WINDOWS_IMPLEMENTATION_PLAN.md
7. docs/AI_PROMPTS/CHATGPT_WN-019_PROMPT.md (this file)
8. docs/AI_PROMPTS/README.md
9. AI_TEAM_HUB.md
10. docs/AI_CHANGELOG.md (append-only)

## Acceptance

- Preserve 55 previous Windows scenarios; add five for 60 total.
- Run Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 build and all 60 tests, then portable candidate package and artifact upload.
- Report only actual test evidence. Local Rust/.NET build has not been run by this agent.
- Real ASUS ExpertBook P1 + POCO M6 5G file push/pull checksum smoke remains owner-local and NOT RUN.

## Exclusions

No Android/Kotlin/Gradle/APK, shared protocol, arbitrary ADB shell, background transfers, network listener, camera/microphone, Firebase/Auth/OAuth, signing, permissions, production deployment, installer or release change.

Rollback: revert WN-019 only; existing USB transfer controls and their no-overwrite/path/size protections remain.