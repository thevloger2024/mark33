# WN-020 — exact allowlist for every internal ADB argument vector

Owner: MARK 33 project owner  
Coordinator / implementer: ChatGPT (GPT-6)  
Repository: thevloger2024/mark33  
Branch: agent/chatgpt/wn-020-exact-adb-command-policy-2026-12-15  
Base: agent/chatgpt/wn-019-phone-file-transfer-integrity-2026-12-15  
Platform: Windows Companion only. Android/Coconut remains FROZEN.

## Goal

Guard the final internal ADB process-launch boundary with a central exact argument-vector policy. A future internal caller must not accidentally execute arbitrary adb shell commands, add extra arguments to an approved operation, or escape fixed file directories.

## Exact approved operations

- Device discovery: devices -l.
- Existing fixed read-only status: shell dumpsys battery; shell df -k /sdcard.
- The five existing public build properties only: manufacturer, model, Android release, API level and security patch.
- One-shot screenshot only: exec-out screencap -p.
- Downloads listing: shell ls -1F /sdcard/Download.
- Existing metadata/checksum operations only: shell stat -c %F or %s with a validated path; shell sha256sum with a validated path.
- Existing stage operations only: shell mv -n with MARK 33 temporary and safe Downloads paths; shell rm -f for a MARK 33 temporary stage.
- Existing transfers only: push with a fully qualified PC source and MARK 33 temporary phone stage; pull with a safe phone Downloads file and MARK 33 temporary PC target.

Remote normal file paths must contain one simple safe filename directly under the fixed Downloads directory. Remote stage names must match .mark33-<32 lowercase hex>.part. Local pull destination must be fully qualified and have the same generated stage basename. No path traversal, extra segments, shell separators or extra arguments are accepted.

## Enforcement

- Call PhoneAdbCommandPolicy.IsAllowed at the beginning of shared internal RunAuthorizedUsbAdbAsync before it launches any process.
- Apply the same guard to the direct devices -l scan path.
- Use the policy for the direct one-shot screenshot command guard.
- Leave the separate read-only public helper narrow; it must not become a general shell API.
- Unknown vectors return a failed result without starting ADB.

## Six deterministic policy tests

1. Existing discovery, fixed status and public property vectors are allowed.
2. Fixed Downloads listing and metadata query vectors are allowed.
3. SHA-256 and MARK 33-owned temporary stage/rename/cleanup vectors are allowed.
4. Only validated push/pull path shapes are allowed.
5. Arbitrary shell/system commands and unlisted properties are rejected.
6. Unsafe paths, extra arguments, malformed vectors and null/empty inputs are rejected.

Tests must call only the pure policy class. They must not start ADB/scrcpy or access a real device.

## Exact ten-file allowlist

1. windows/src/Mark33.Windows.App/Services/PhoneAdbCommandPolicy.cs (new)
2. windows/src/Mark33.Windows.App/Services/PhoneToolService.cs
3. windows/tests/Mark33.Windows.Tests/PhoneAdbCommandPolicyTests.cs (new)
4. windows/tests/Mark33.Windows.Tests/Program.cs
5. windows/README.md
6. docs/WINDOWS_IMPLEMENTATION_PLAN.md
7. docs/AI_PROMPTS/CHATGPT_WN-020_PROMPT.md (this file)
8. docs/AI_PROMPTS/README.md
9. AI_TEAM_HUB.md
10. docs/AI_CHANGELOG.md (append-only)

## Acceptance

- Preserve 60 previous Windows scenarios; add six for 66 total.
- Run Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 build and all 66 tests, then pinned tool verification and portable ZIP upload.
- Report only actual CI/test evidence. No local Rust/.NET build has been run by this agent yet.
- Real ASUS ExpertBook P1 + POCO M6 5G USB smoke remains owner-local and NOT RUN.

## Exclusions

No Android/Kotlin/Gradle/APK, shared protocol, arbitrary shell interface, new ADB operation outside the listed existing set, new permission, Firebase/Auth/OAuth, signing, network listener, production deployment, installer or release change.

Rollback: revert WN-020 only; retain existing USB features and Android/Coconut freeze.
