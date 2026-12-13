# Coconut APK Release & Class Hub Distribution Plan

**Status: BLOCKED — no signed release APK is available to publish.**  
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

## 2. Source audit snapshot (2026-12-13)

- Android Gradle module exists at repository root under app/; the native Kotlin/Jetpack Compose source, manifest, resources and three JVM test files are present.
- Gradle app identity currently reads applicationId = com.aistudio.coconut.m33kvt, versionCode = 1, versionName = 0.1.0, minSdk = 26, targetSdk = 36, compileSdk = 36.
- The MARK 33 AI changelog records that Google AI Studio previously reported a debug APK build and 12 local JVM unit tests passing in its workspace.
- That same record marks Android Lint and physical POCO M6 5G / Android 15 instrumentation, UI and device checks as NOT RUN.
- GitHub main currently has no MARK 33 Actions workflow runs and no published GitHub Releases.
- The tracked MARK 33 root does not contain a debug.keystore. app/build.gradle.kts currently points both debug and release signing at a custom debugConfig whose keystore path is the root-level debug.keystore. No stable owner-controlled release signing identity is evidenced in this repository.
- The README's previous “application code not yet implemented” statement was stale at the time of this audit; the source files now exist. Their presence does not mean the release gates have passed.

## 3. Release blockers — do not bypass

1. **Stable signing:** The owner-controlled release keystore, alias, and signing certificate fingerprint must be established and protected as CI secrets. Never publish a release signed with an ephemeral or rotating CI debug key. Never commit a keystore or passwords.
2. **Reproducible CI:** Add and run a MARK 33 Android CI workflow that performs the Gradle build, JVM unit tests, lint/static checks and APK verification from a clean GitHub checkout. Record the exact run and artifact.
3. **Device QA:** Install and launch the candidate on the owner's POCO M6 5G running Android 15. Verify first launch, permissions, pairing/diagnostics screens, rotation/background recovery and uninstall/reinstall behavior. Do not claim device verification without evidence.
4. **Package and upgrade identity:** Verify the expected package ID, monotonically increasing version code, version name and release certificate. Preserve this signing identity for all future updates.
5. **Security and licenses:** Review permissions, exported components, dependency licenses/notices and release contents. Do not package credentials, debug keys or personal device data.

A prior AI Studio debug build/test report is useful history, but it does not replace a clean CI release build, stable signing or target-device QA.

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

**Not published. No APK has been copied to Class Hub, no public download URL has been created, and no production deployment has been run.** The task is paused at the release-readiness gate because the stable signing identity, clean GitHub CI evidence and physical-device checks are not available in the current audit.

Next action: establish the stable owner-held release signing key and CI secret configuration, then run the clean MARK 33 release build and device QA before making the Class Hub hosting change.
