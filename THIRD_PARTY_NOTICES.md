# Coconut (MARK 33 Android) — Third-Party Dependency & License Notices

This file documents all third-party libraries and bundled fonts included in the **Coconut** Android APK.
No Windows binaries (ADB Platform Tools, scrcpy) and no Firebase SDKs are bundled in this Android build.

| Component | Exact Version | Official Source | License (SPDX) | Redistribution & Notice Summary |
|---|---|---|---|---|
| AndroidX Core KTX | 1.16.0 | https://developer.android.com/jetpack/androidx/releases/core | Apache-2.0 | Permissive; retain Apache-2.0 notice |
| AndroidX Lifecycle (Runtime / Compose / ViewModel) | 2.9.0 | https://developer.android.com/jetpack/androidx/releases/lifecycle | Apache-2.0 | Permissive; retain Apache-2.0 notice |
| AndroidX Activity Compose | 1.10.1 | https://developer.android.com/jetpack/androidx/releases/activity | Apache-2.0 | Permissive; retain Apache-2.0 notice |
| Jetpack Compose BOM (UI, Graphics, Material3, Icons) | 2025.05.00 | https://developer.android.com/jetpack/compose/bom | Apache-2.0 | Permissive; retain Apache-2.0 notice |
| AndroidX Navigation Compose | 2.9.0 | https://developer.android.com/jetpack/androidx/releases/navigation | Apache-2.0 | Permissive; retain Apache-2.0 notice |
| AndroidX DataStore Preferences | 1.1.4 | https://developer.android.com/jetpack/androidx/releases/datastore | Apache-2.0 | Permissive; retain Apache-2.0 notice |
| Kotlin Coroutines (Android / Test) | 1.10.2 | https://github.com/Kotlin/kotlinx.coroutines | Apache-2.0 | Permissive; retain Apache-2.0 notice |
| Kotlinx Serialization JSON | 1.8.1 | https://github.com/Kotlin/kotlinx.serialization | Apache-2.0 | Permissive; retain Apache-2.0 notice |
| ZXing Core (`com.google.zxing:core`) | 3.5.3 | https://github.com/zxing/zxing | Apache-2.0 | Pure Java QR encoder; retain Apache-2.0 notice |
| AndroidX CameraX (Core, Camera2, Lifecycle, Video, View) | 1.4.2 | https://developer.android.com/jetpack/androidx/releases/camera | Apache-2.0 | Official Jetpack camera capture library; retain Apache-2.0 notice |
| Space Grotesk Font | Bundled via Google Fonts | https://fonts.google.com/specimen/Space+Grotesk | OFL-1.1 | SIL Open Font License 1.1; bundled in `res/font/` |
| JetBrains Mono Font | Bundled via Google Fonts | https://fonts.google.com/specimen/JetBrains+Mono | OFL-1.1 | SIL Open Font License 1.1; bundled in `res/font/` |
| JUnit 4 (test only) | 4.13.2 | https://junit.org/junit4/ | EPL-1.0 | Unit test dependency only; not packaged in APK |

## Removal / Update Policy
- All library versions are pinned explicitly in `gradle/libs.versions.toml`.
- Firebase SDKs remain **not included** per `docs/FIREBASE_GUIDANCE.md`.
- ADB and scrcpy binaries remain assigned to the Windows companion installer (`windows/`) per `docs/AI_OWNERSHIP.md`.
