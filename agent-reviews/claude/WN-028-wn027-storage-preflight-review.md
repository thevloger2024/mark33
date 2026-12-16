# WN-028 — Independent Read-Only Review of Merged WN-027 Phone/PC Free-Space Preflight

**Task ID:** WN-028  
**Agent:** Claude (reviewer)  
**Date/Time (Asia/Kolkata):** 2026-12-16  
**Read Confirmation:** AI_TEAM_HUB.md, AGENTS.md, PROJECT_SAFETY_RULES.md, docs/AI_OWNERSHIP.md, docs/QUALITY_GATES.md, docs/WINDOWS_IMPLEMENTATION_PLAN.md, docs/AI_PROMPTS/PHASED_AGENT_WORKFLOW.md — **YES**  
**Base Commit (Main at Assignment):** `44b05b6563fcd8aa5dd5c96868dd5c5002d01c51`  
**WN-027 Delta:** Base `74abc28a135718e3ce083ea935c3342de4f315e4` → Head `ecafcb0771deaea5a651ba14be42f9285c483153` (merged into WN-026 at `a7147c413679834d6eff3a18585ed378906eb543`, promoted to main via PR #101)  
**WN-027 CI:** PR #100 run #221 (`49588706104`) — SUCCESS, 103/103 Windows scenarios + Rust/.NET/portable-package gates  
**Delivery Mode:** CHAT_HANDOFF — no push/PR by reviewer  
**Android/Coconut Freeze Respected:** YES  

---

## 1. Scope and Comparison Boundary

This review covers **only the WN-027 delta** from base `74abc28a135718e3ce083ea935c3342de4f315e4` (WN-026 head) to head `ecafcb0771deaea5a651ba14be42f9285c483153`. Behavior introduced by WN-026 (cancellation) or earlier milestones is **not attributed to WN-027**.

### Changed Source Files (WN-027 Delta)

| File | Status | Notes |
|------|--------|-------|
| `windows/src/Mark33.Windows.App/Services/PhoneFileTransferSpacePolicy.cs` | **NEW** | Pure policy helper — 10 lines |
| `windows/src/Mark33.Windows.App/Services/PhoneToolService.cs` | **MODIFIED** | Two preflight insertions: upload (lines ~315–338) and download (lines ~525–537) |
| `windows/tests/Mark33.Windows.Tests/PhoneFileTransferSpacePolicyTests.cs` | **NEW** | Six deterministic policy tests |
| `windows/tests/Mark33.Windows.Tests/Program.cs` | **MODIFIED** | Six scenario registrations; total updated 97 → 103 |

### Supporting Context Files (Read-Only for Cross-Check)

- `PhoneFileTransferPolicy.cs` — constants, path safety, size limits
- `PhoneDeviceStatusParser.cs` — `ParseStorage` with duplicate-mount rejection
- `PhoneDeviceStatusParsePolicy.cs` — `TryAddUniqueMountPoint`
- `PhoneAdbCommandPolicy.cs` — allowlist including `shell df -k /sdcard`
- `PhoneFileTransferIntegrityPolicy.cs` — SHA-256 verification (unchanged by WN-027)
- `PhoneFileTransferCancellationTests.cs` — WN-026 cancellation (unchanged by WN-027)

---

## 2. Findings

### CRITICAL — None

### HIGH — None

### MEDIUM

#### WN28-MED-01: Phone Storage Query Uses Read-Only Allowlist Path, But Upload Path Validates Against Same Allowlist Twice
**File:** `PhoneToolService.cs` (upload preflight, lines ~313–338)  
**Scenario:** `PushPhoneDownloadAsync` calls `RunReadOnlyDeviceCommandAsync` with `["shell", "df", "-k", "/sdcard"]` for the storage preflight. `RunReadOnlyDeviceCommandAsync` delegates to `RunAuthorizedUsbAdbAsync` after checking `IsAllowedReadOnlyDeviceCommand`. `RunAuthorizedUsbAdbAsync` **also** checks `PhoneAdbCommandPolicy.IsAllowed` for the same arguments.  
**Impact:** Double validation is not incorrect, but it is redundant. The read-only allowlist in `PhoneToolService.IsAllowedReadOnlyDeviceCommand` (lines 641–652) and the full allowlist in `PhoneAdbCommandPolicy.IsAllowed` (lines 36–38) both contain the exact same vector. A future change to one but not the other could create a mismatch.  
**Recommendation:** Consider centralizing the allowlist check to a single location, or document that both must stay in sync. This is a maintainability concern, not a runtime defect.

#### WN28-MED-02: Download Preflight Uses `DriveInfo.AvailableFreeSpace` Without Distinguishing Volume Types
**File:** `PhoneToolService.cs` (download preflight, lines ~1075–1104, `TryGetLocalAvailableFreeSpace`)  
**Scenario:** The method resolves the destination path's root via `Path.GetPathRoot` and queries `DriveInfo.AvailableFreeSpace`. On Windows, this works for fixed drives, removable drives, and network-mapped drives. However, `AvailableFreeSpace` on a network share may return the quota or the underlying server free space, not necessarily the caller's effective write limit.  
**Impact:** A download could pass the preflight but fail at the `File.Move` stage if the network share enforces per-user quotas. The current error message ("The selected PC destination drive does not have enough free space") would be misleading in that case.  
**Recommendation:** Document the limitation in the method's XML comment. Consider catching `IOException` at the `File.Move` stage and mapping it to a clearer message (the existing catch at line 592–596 already handles "destination exists or unavailable" but not quota-exceeded distinctly). This is a UX clarity issue, not a safety issue.

#### WN28-MED-03: Upload Preflight Does Not Re-Validate Device Authorization Between Scan and Storage Query
**File:** `PhoneToolService.cs` (upload preflight, lines ~313–338)  
**Scenario:** `PushPhoneDownloadAsync` first calls `ListPhoneDownloadsAsync` (which scans and validates `CanOpenScreen`), then calls `RunReadOnlyDeviceCommandAsync` for the storage query. There is a small time window where the device could be disconnected or lose authorization between the two calls.  
**Impact:** If the device disconnects, `RunReadOnlyDeviceCommandAsync` will fail (ADB returns non-zero or the device is no longer in the list), and the upload is aborted with "Could not verify free space on phone shared storage." This is a **fail-closed** outcome — correct behavior. The error message is slightly imprecise (it says "could not verify free space" rather than "device disconnected"), but the transfer is correctly blocked.  
**Recommendation:** No change required. The fail-closed behavior is correct. Consider a more specific error message in a future iteration if desired.

### LOW

#### WN28-LOW-01: Policy Helper `HasEnoughSpace` Does Not Guard Against `long.MaxValue` Arithmetic
**File:** `PhoneFileTransferSpacePolicy.cs` (lines 5–9)  
**Scenario:** The policy checks `requiredBytes <= PhoneFileTransferPolicy.MaximumTransferBytes` (512 MiB) and `availableBytes >= requiredBytes`. Since `MaximumTransferBytes` is a constant well within `long` range, and both inputs are validated as `>= 0` before the comparison, overflow is not possible in practice. However, the method is `public static` and could theoretically be called with `requiredBytes = long.MaxValue` and `availableBytes = long.MaxValue`, which would pass `availableBytes >= requiredBytes` but exceed the maximum transfer limit (the first check catches this).  
**Impact:** None in current usage — all callers validate `requiredBytes` against `MaximumTransferBytes` first.  
**Recommendation:** No change needed. The existing guards are sufficient.

#### WN28-LOW-02: Zero-Byte Transfer Edge Case in Upload Path
**File:** `PhoneToolService.cs` (upload preflight, line ~333)  
**Scenario:** `HasEnoughSpace(0, phoneStorage.FreeBytes)` returns `true` for any `FreeBytes >= 0` (including 0). A zero-byte file upload would pass the preflight.  
**Impact:** Zero-byte files are valid (e.g., empty config files). The subsequent SHA-256 computation and ADB push would handle them correctly. No defect.  
**Recommendation:** None. The test `AllowsZeroByteTransferWithoutFreeSpace` explicitly covers this.

#### WN28-LOW-03: Test Coverage for `TryGetLocalAvailableFreeSpace` Is Indirect Only
**File:** `PhoneFileTransferSpacePolicyTests.cs` / `Program.cs`  
**Scenario:** The six WN-027 tests cover `PhoneFileTransferSpacePolicy.HasEnoughSpace` in isolation. The integration of `TryGetLocalAvailableFreeSpace` into `PullPhoneDownloadAsync` is not directly unit-tested (no test mocks `DriveInfo`). The existing test `PhoneFileTransferServiceTests.RefusesExistingOrUnsafeDestinations` validates destination path safety but not the free-space preflight.  
**Impact:** The preflight logic is exercised only in the full integration path (which would require a real drive). This is consistent with the project's pattern of testing policy helpers in isolation and relying on the fake-core harness for integration scenarios.  
**Recommendation:** Consider adding a test that exercises the download preflight with a mocked or real temporary directory, but this is a test-coverage gap, not a source defect.

#### WN28-LOW-04: Error Message Consistency — "Free Space" vs "Available Free Space"
**Files:** `PhoneToolService.cs` (lines 320–322, 336–338, 527–529, 534–536)  
**Scenario:** Upload failure: "Could not verify free space on phone shared storage" / "Phone shared storage does not have enough reported free space." Download failure: "Could not verify free space on the selected PC destination drive" / "The selected PC destination drive does not have enough free space."  
**Impact:** Minor inconsistency — "reported free space" appears only in the phone upload message. The PC download message omits "reported."  
**Recommendation:** Align wording for consistency (e.g., both use "reported free space" or neither). Cosmetic only.

---

## 3. Test Evidence

| Test Category | Run Status | Notes |
|---------------|------------|-------|
| WN-027 Policy Tests (6 scenarios) | **NOT RUN** by reviewer | Registered in `Program.cs` lines 66–71; CI run #221 reports 103/103 PASS |
| Full Windows Test Suite (103 scenarios) | **NOT RUN** by reviewer | CI run #221 (`49588706104`) SUCCESS per hub |
| Rust fmt / tests / Clippy / Release | **NOT RUN** by reviewer | CI run #221 SUCCESS per hub |
| .NET Build / WPF Scenarios / Portable ZIP | **NOT RUN** by reviewer | CI run #221 SUCCESS per hub |
| ASUS ExpertBook P1 + POCO M6 5G Physical Smoke | **NOT RUN** | Explicitly NOT RUN per hub; owner-local |

**Reviewer Verification:** Source blob SHAs at WN-027 head `ecafcb0771deaea5a651ba14be42f9285c483153` match the reviewed files. No source edits were made by this reviewer.

---

## 4. Out-of-Scope Observations (Not Findings)

1. **WN-026 Cancellation Integration:** The cancellation policy (`PhoneFileTransferCancellationPolicy`) is orthogonal to the space preflight. The preflight runs **before** `Begin()` is called in both upload and download paths, so a cancelled transfer never reaches the preflight. No conflict.

2. **SHA-256 Integrity (WN-019):** Unchanged by WN-027. The preflight runs before checksum computation/upload, preserving the integrity guarantee.

3. **ADB Command Allowlist (WN-020):** The `shell df -k /sdcard` vector was already allowlisted in WN-014/WN-020. WN-027 reuses it correctly.

4. **Duplicate Mount Rejection (WN-025):** `PhoneDeviceStatusParser.ParseStorage` returns `null` on duplicate mount points, which the upload preflight treats as "could not be safely read" — correct fail-closed behavior.

5. **Android/Coconut Freeze:** Respected. No Android source, Gradle, APK, Firebase, signing, permissions, or workflow changes.

---

## 5. Summary

The WN-027 implementation correctly adds a **point-in-time free-space preflight** for both upload (phone `/sdcard`) and download (PC destination volume) paths. The design is minimal, reuses existing allowlisted ADB commands and parsers, and fails closed when space cannot be verified or is insufficient.

**No CRITICAL or HIGH findings.**  
**Two MEDIUM findings** are maintainability/clarity items (double allowlist check, network-share quota ambiguity).  
**Four LOW findings** are edge-case documentation or cosmetic items.

The implementation is **compatible with WN-026 cancellation**, **preserves WN-019 SHA-256 integrity**, **respects the ADB command allowlist**, and **does not violate the Android/Coconut freeze**.

---

## 6. Proposed Append-Only Changelog Entry

```markdown
## 2026-12-16 — Claude (Opus 5.5) — WN-028 read-only review of merged WN-027 phone/PC free-space preflight

- **Task:** WN-028 independent review of WN-027 delta (base `74abc28a` → head `ecafcb07`, merged via PR #100/#101 to main `44b05b6`).
- **Scope:** `PhoneFileTransferSpacePolicy.cs` (new), `PhoneToolService.cs` (upload/download preflight insertions), `PhoneFileTransferSpacePolicyTests.cs` (new, 6 tests), `Program.cs` (6 registrations, total 103).
- **Findings:** 0 CRITICAL, 0 HIGH, 2 MEDIUM (WN28-MED-01 double allowlist validation; WN28-MED-02 network-share quota ambiguity in download preflight), 4 LOW (WN28-LOW-01 policy helper overflow theoretical; WN28-LOW-02 zero-byte upload edge case covered; WN28-LOW-03 download preflight integration test gap; WN28-LOW-04 error message wording consistency).
- **Compatibility:** WN-026 cancellation runs after preflight — no conflict. WN-019 SHA-256 integrity preserved. WN-025 duplicate-mount rejection feeds into preflight fail-closed. ADB allowlist reuse correct.
- **Tests:** CI run #221 SUCCESS (103/103 + Rust/.NET/portable gates) per hub. Local runtime NOT RUN. Physical ASUS/POCO smoke NOT RUN.
- **Safety:** Android/Coconut freeze respected: YES. No source/test/document edits by reviewer.
- **Delivery:** CHAT_HANDOFF — this report + proposed changelog append. No push/PR.
```

---

**Report Path:** `agent-reviews/claude/WN-028-wn027-storage-preflight-review.md`  
**Status:** REVIEW COMPLETE — ready for coordinator integration