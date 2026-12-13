# Coconut APK Release & Class Hub Distribution Plan

**Status: BLOCKED — only an experimental debug-signed Coconut 0.8.0-rc1 APK is available; no owner-signed production release is ready to publish.**  
**Owner request:** Make the MARK 33 Android app (Coconut) directly downloadable from the Class Hub website so installation does not depend on USB/ADB.  
**Request date:** 2026-12-13 (Asia/Kolkata)  
**Source repository:** https://github.com/thevloger2024/mark33  
**Distribution repository:** https://github.com/thevloger2024/class-hub  
**Intended Firebase Hosting URL:** https://classhub4u.web.app/downloads/coconut.apk

## 1. Product and repository boundaries

- The APK is **Coconut**, the Android deliverable of MARK 33. It is not the Class Hub Android application.
- Keep all Coconut Android source in the MARK 33 repository. Do not copy or merge the MARK 33 application source into MARK 32/Class Hub.
- Class Hub is only the public download host and may contain the released APK binary plus a small download link/page and the necessary Firebase Hosting headers.
- Do not replace or overwrite the existing Class Hub APK route /downloads/classhub.apk or its existing release/rollback artifact.
- Production website hosting remains Firebase Hosting (classhub4u target). Do not use Netlify or Vercel for production. Do not create a new Cloudflare Pages deployment for this task.
- No website authentication, OAuth, Firestore, Storage rules, student/course data, video playback or existing deployments may be changed for this download feature.

## 2. Source audit snapshot (2026-12-13; refreshed after Coconut 0.8.0-rc1)

- Android Kotlin/Jetpack Compose source remains in the repository-root app/ workspace; no source migration is approved.
- Current Gradle identity/configuration: applicationId = com.aistudio.coconut.m33kvt, versionCode = 2, versionName = 0.8.0-rc1, minSdk = 26, targetSdk = 36 and compileSdk = 36.
- app/coconut.apk is a 23 MB experimental debug APK. Recorded artifact SHA-256: 610f582980df299b8383892b37cf203229978d40c6156394fe909c5ae13d59a0.
- Recorded APK signer subject: CN=Android Debug. The older changelog contains a certificate-fingerprint string of only 33 hexadecimal characters; it is incomplete and must not be reported as a full SHA-256. Re-capture the complete fingerprint from apksigner before release.
- The owner-reported latest local verification is :app:assembleDebug **PASS**, Android Lint **0 errors**, **46/46 JVM unit tests PASS**, and apksigner verify **PASS**. This documentation refresh did not rerun these commands.
- app/build.gradle.kts currently assigns debugConfig to both debug and release build types. The release type is therefore not using an independently established owner-controlled production signing identity. The debug keystore must not be committed or exposed.
- Instrumentation/Compose UI tests and physical POCO M6 5G / Android 15 device QA remain **NOT RUN**. The APK is for owner testing, not public distribution.
- Keep the package/application ID stable and versionCode monotonically increasing. Debug signer continuity is required for in-place updates of debug test APKs; production signing requires a separate migration/backup decision.
- Android Kotlin/Jetpack Compose source remains in the repository-root `app/` workspace; no source migration is approved.
- Current Gradle identity/configuration: `applicationId = com.aistudio.coconut.m33kvt`, `versionCode = 2`, `versionName = 0.8.0-rc1`, `minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`.
- `app/coconut.apk` is a 23 MB experimental debug APK. Recorded SHA-256: `610f582980df299b8383892b37cf203229978d40c6156394fe909c5ae13d59a0`.
- Recorded APK signer: `CN=Android Debug`; certificate SHA-256: `252b7d43ddce5900f819cf4a39dcdb6d4`.
- The owner-reported latest local verification is `:app:assembleDebug` **PASS**, Android Lint **0 errors**, **46/46 JVM unit tests PASS**, and `apksigner verify` **PASS**. The documentation refresh did not rerun these commands; see the append-only AI changelog for recorded artifact/build evidence.
- `app/build.gradle.kts` currently assigns `debugConfig` to both the `debug` and `release` build types. The release type is therefore not using an independently established owner-controlled production signing identity. The debug keystore is not to be committed or exposed.
- Instrumentation/Compose UI tests and physical POCO M6 5G / Android 15 device QA remain **NOT RUN**. The APK is for owner testing, not public distribution.
- The plan must keep the package/application ID stable and versionCode monotonically increasing. Debug signer continuity is required for in-place updates of debug test APKs; production signing requires a separate migration/backup decision.

## 3. Release blockers — do not bypass

1. **Stable signing:** The owner-controlled release keystore, alias, and signing certificate fingerprint must be established and protected as CI secrets. Never publish a release signed with an ephemeral or rotating CI debug key. Never commit a keystore or passwords.
2. **Reproducible CI:** Add and run a MARK 33 Android CI workflow that performs the Gradle build, JVM unit tests, lint/static checks and APK verification from a clean GitHub checkout. Record the exact run and artifact.
3. **Device QA:** Install and launch the candidate on the owner's POCO M6 5G running Android 15. Verify first launch, permissions, pairing/diagnostics screens, rotation/background recovery and uninstall/reinstall behavior. Do not claim device verification without evidence.
4. **Package and upgrade identity:** Verify the expected package ID, monotonically increasing version code, version name and release certificate. Preserve this signing identity for all future updates.
5. **Security and licenses:** Review permissions, exported components, dependency licenses/notices and release contents. Do not package credentials, debug keys or personal device data.

A prior AI Studio debug build/test report is useful history, but it does not replace a clean CI release build, stable signing or target-device QA.

## 3.1 Upgrade and signing continuity

1. Keep applicationId unchanged for normal Coconut updates. Increase versionCode for every installable candidate; never reuse a versionCode.
2. Preserve the current debug certificate for debug-to-debug test upgrades. Store the debug keystore outside Git and record the complete fingerprint; never substitute an ephemeral debug key without an explicit test-data migration decision.
3. Configure production release signing separately from debug signing. Use an owner-controlled keystore and protected local/CI secrets. Release assembly must fail clearly if the production key is absent. Never place keystore files, passwords or secret aliases in source control.
4. A production APK signed by a different certificate cannot update the currently installed debug-signed APK in place. Before the first production install, plan export/backup of valuable local app data and obtain explicit owner approval for uninstall/reinstall.
5. Verify both upgrade paths separately: prior debug APK → new debug APK; and clean install → production-signed APK. Do not claim cross-signature upgrade support.
1. Keep `applicationId` unchanged for normal Coconut updates. Increase `versionCode` for every installable candidate; do not reuse a versionCode.
2. Preserve the current debug certificate for debug-to-debug test upgrades. Store the debug keystore outside Git and record its fingerprint; never substitute an ephemeral debug key without an explicit test-data migration decision.
3. Configure production release signing separately from debug signing. Use an owner-controlled keystore and protected local/CI secrets. Release assembly must fail clearly if the production key is absent. Never place keystore files, passwords or aliases with secrets in source control.
4. A production APK signed by a different certificate cannot update the currently installed debug-signed APK in place. Before the first production install, plan export/backup of any valuable local app data and obtain explicit owner approval for uninstall/reinstall.
5. Verify both upgrade paths separately: prior debug APK → new debug APK; and clean install → production-signed APK. Do not claim cross-signature upgrade support.

## 4. Class Hub delivery design (after all release gates pass)

1. Place the approved signed APK in the Class Hub repository at public/downloads/coconut.apk (versioned archival files may also be kept separately without deleting old releases).
2. Add a dedicated Firebase Hosting header rule for /downloads/coconut.apk with:
   - Content-Type: application/vnd.android.package-archive
   - Content-Disposition: attachment; filename="Coconut.apk"
   - an appropriate non-stale cache policy for the stable download URL.
3. Add a clear public “Download Coconut” link on an appropriate Class Hub public page. It must work without requiring Class Hub sign-in and must not intercept or change login/auth flows.
4. Keep the existing /downloads/classhub.apk rule and Class Hub app artifact unchanged.
5. Run the existing Class Hub lint/build and Firebase artifact checks. Confirm the APK is present in dist/downloads/ and is not accidentally added to the PWA precache.
6. Deploy only through the existing Firebase Hosting live workflow after review. Verify the deployed URL returns the APK bytes with the correct MIME and attachment headers, then download/install on the target phone.

## 5. Acceptance criteria

- [ ] MARK 33 clean CI build and all required JVM tests pass.
- [ ] Android Lint/static checks pass with no release-blocking issue.
- [ ] APK is signed with the owner-controlled stable release certificate; apksigner verify passes and certificate fingerprint is recorded.
- [ ] POCO M6 5G / Android 15 installation and launch checks pass.
- [ ] APK package/version/checksum are recorded in the release notes.
- [ ] Class Hub contains a separate /downloads/coconut.apk asset and download link; its own APK route remains intact.
- [ ] Firebase Hosting deployment succeeds and direct download is verified from the public URL.
- [ ] No auth, OAuth, Firebase rules/data, course content, Netlify, Vercel or unrelated hosting changes occur.

## 6. Current execution status

**Not published.** No APK has been copied to Class Hub, no public download URL has been created, and no production deployment has been run. app/coconut.apk remains an experimental debug-signed 0.8.0-rc1 test artifact only.

- Owner-reported current local checks: Gradle debug build **PASS**, Android Lint **0 errors**, **46/46 JVM tests PASS**, and APK signature verification **PASS**. This plan refresh did not rerun them.
- Production signing: **BLOCKED** — the Gradle release build type currently reuses debugConfig; no separate owner-controlled production signing identity is configured.
- Complete certificate fingerprint: **NOT RECORDED** — recapture the full 64-hex-character SHA-256 before release.
**Not published.** No APK has been copied to Class Hub, no public download URL has been created, and no production deployment has been run. `app/coconut.apk` remains an experimental debug-signed 0.8.0-rc1 test artifact only.

- Owner-reported current local checks: Gradle debug build **PASS**, Android Lint **0 errors**, **46/46 JVM tests PASS**, and APK signature verification **PASS**. This plan refresh did not rerun them.
- Production signing: **BLOCKED** — the Gradle release build type currently reuses `debugConfig`; no separate owner-controlled production signing identity is configured.
- Automated clean Android CI evidence: **NOT ESTABLISHED** in this audit.
- Instrumentation/UI and physical POCO M6 5G / Android 15 QA: **NOT RUN**.
- Class Hub copy/deployment/public URL verification: **NOT RUN**.

**Next action:** Google AI Studio should implement U0 signing separation and Android test/CI hardening in its Android-owned workspace, while preserving the current debug update identity. Then complete POCO device QA and the first debug-to-production migration decision. Do not modify Class Hub or publish the APK until every P8/P9 acceptance criterion is met.
**Next action:** Google AI Studio should implement the U0 signing separation and Android test/CI hardening in its Android-owned workspace, while preserving the current debug update identity. Then complete POCO device QA and the first debug-to-production migration decision. Do not modify Class Hub or publish the APK until every P8/P9 acceptance criterion is met.
