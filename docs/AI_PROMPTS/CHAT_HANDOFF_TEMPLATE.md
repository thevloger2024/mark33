# MARK 33 — AI Chat Handoff Template (No Git Push Required)

Use this when an AI cannot safely create its own Git branch/PR, has no terminal, has read-only repository access, or works in a separate AI cloud/chat workspace.

**Important:** the AI must still complete its assigned work. No Git push/pull failure should turn a finished review into a useless blocker. The owner forwards this deliverable to ChatGPT; ChatGPT handles GitHub integration.

## Required output

The AI must return every authorized file in full, not just a summary. Attach actual files where supported; otherwise include complete contents in chat.

~~~text
DELIVERY MODE: CHAT_HANDOFF
TASK ID:
AGENT:
PHASE:
DATE/TIME (Asia/Kolkata):
BASE MAIN SHA: <exact verified SHA, or UNKNOWN>
SOURCE SNAPSHOT:
WORKSPACE TYPE: <AI cloud workspace / chat attachment / GitHub read-only / other>
GIT STATUS: NOT COMMITTED / NOT PUSHED / NO PR
PUSH PERMISSION: CANNOT VERIFY or NOT AVAILABLE
SANITIZED GIT ERROR: <exact error or NONE>
ANDROID/Coconut freeze respected: YES
~~~

### File 1 — exact repository path

Path: agent-reviews/<agent>/<task-report>.md

Return the entire replacement file, including its title, task ID, reviewed paths, findings, evidence, confidence, risks and conclusion.

~~~markdown
<COMPLETE FILE CONTENT — DO NOT OMIT SECTIONS>
~~~

### File 2 — append-only changelog entry

Path: docs/AI_CHANGELOG.md

Return only the complete new dated section to append. Do not reproduce or rewrite the existing AI_CHANGELOG.md.

~~~markdown
<COMPLETE APPEND-ONLY CHANGELOG SECTION>
~~~

### File 3 — optional patch

If a unified patch is useful, provide the complete patch for the exact files above. The patch is supplemental; it does not replace the complete file contents unless the coordinator explicitly accepts patch-only delivery.

~~~diff
<COMPLETE PATCH, OR WRITE "NOT PROVIDED">
~~~

### Verification and handoff

- Files reviewed:
- Exact source base / commit:
- Findings classified as VERIFIED / POSSIBLE RISK / DISPROVEN / NOT VERIFIED:
- Commands actually run:
- Tests: PASS / FAIL / NOT RUN:
- Remaining uncertainty:
- Exact next command the owner can send:
- Explicit statement: no source implementation was performed unless separately authorized.

## No-Git handoff rules

- Do not ask the owner to run git pull, git push, create a branch, stage files or create a PR.
- Do not send a PowerShell publishing script by default.
- Do not claim a PR, commit or repository file exists until verified.
- If the content does not fit in one message, send PART 1 OF N, PART 2 OF N, and continue until every file is complete. Never replace content with "..." or a summary.
- The owner only forwards your output/attachments to ChatGPT. ChatGPT checks and integrates the files into the correct repo/branch/PR.
- If the source files are not available, do not invent the review. Switch to SOURCE_REQUEST and list the exact missing file paths.