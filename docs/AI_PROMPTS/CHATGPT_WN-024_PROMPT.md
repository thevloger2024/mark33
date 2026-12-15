# WN-024 — fail-closed screenshot PNG chunk-structure validation

**Coordinator:** ChatGPT (GPT-6)  
**Repository:** thevloger2024/mark33  
**Base branch:** agent/chatgpt/wn-023-scrcpy-session-exit-events-2026-12-15  
**Feature branch:** agent/chatgpt/wn-024-png-chunk-structure-validation-2026-12-15  
**Platform:** Windows Companion only. Android/Coconut remains FROZEN.

## Goal

Harden the existing user-initiated screenshot PNG validator. This is a parser correctness/security batch, not a screenshot UI feature, decoder, viewer or new device operation.

## Exact behavior

- Keep the existing 32 MiB maximum, 8192 pixel dimension ceiling, 64 million-pixel ceiling, CRC validation, IEND-last/no-trailing-data checks and local no-overwrite save behavior.
- Accept only four-byte ASCII-letter chunk names. The reserved third chunk-name character must be uppercase.
- Validate IHDR is exactly 13 bytes, dimensions are positive and bounded, color type / bit depth is a legal PNG combination, compression and filter methods are zero, and interlace method is zero or one.
- Fail closed on unknown critical chunks. Continue accepting valid ancillary chunks.
- PLTE is allowed only for truecolor, indexed and truecolor-alpha color types; its byte length must be complete RGB triples (1 to 256 entries). Indexed palettes must not exceed the number of values representable by the image bit depth.
- Indexed PNGs require PLTE before IDAT.
- All IDAT chunks must be consecutive. Reject IDAT after an intervening chunk.
- Keep exactly one IHDR; require image data before IEND; IEND must be zero length and no bytes may follow it.
- Validate the existing CRC for every chunk before applying the chunk-sequence policy. Do not add compression/decompression or raster-decoder dependencies.

## Five pure deterministic tests

1. Legal IHDR color-type / bit-depth matrix is accepted.
2. Invalid bit depth/color type, compression, filter, interlace and dimensions are rejected.
3. Chunk names obey ASCII-letter/reserved-third-character rules; unknown critical vs ancillary chunk types are classified correctly.
4. PLTE length/color-type/indexed-depth constraints are enforced.
5. Indexed PLTE-before-IDAT and contiguous-IDAT ordering are enforced; unknown critical chunks fail closed.

Tests must run entirely in memory. Do not launch ADB, scrcpy, another process or a phone.

## Exact ten-file allowlist

1. `windows/src/Mark33.Windows.App/Services/PhoneScreenshotPngChunkPolicy.cs` (new)
2. `windows/src/Mark33.Windows.App/Services/PhoneScreenshotPolicy.cs`
3. `windows/tests/Mark33.Windows.Tests/PhoneScreenshotPngStructurePolicyTests.cs` (new)
4. `windows/tests/Mark33.Windows.Tests/Program.cs`
5. `windows/README.md`
6. `docs/WINDOWS_IMPLEMENTATION_PLAN.md`
7. `docs/AI_PROMPTS/CHATGPT_WN-024_PROMPT.md` (this prompt)
8. `docs/AI_PROMPTS/README.md`
9. `AI_TEAM_HUB.md`
10. `docs/AI_CHANGELOG.md` (append-only)

## Acceptance / verification

- Preserve 82 previous Windows scenarios and add five: **87 total**.
- No project dependency change or workflow change.
- Require Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 Release and all 87 scenarios, pinned tool-manifest checks and portable ZIP upload.
- Report CI PASS only after the workflow on this exact PR head succeeds.
- Real ASUS ExpertBook P1 + POCO M6 5G screenshot smoke remains owner-local and NOT RUN until actually tested.

## Explicit exclusions

No Android/Kotlin/Gradle/APK, shared protocol, ADB command, new permissions, Firebase/Auth/OAuth, signing, network transport, screenshot recording, clipboard, camera/microphone, deployment, installer or release change.

**Rollback:** revert WN-024 only; retain WN-023 screen-session lifecycle and all prior USB/screenshot protections.
