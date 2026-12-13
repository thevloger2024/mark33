package com.mark33.coconut.core

import kotlinx.serialization.Serializable

@Serializable
data class ThirdPartyLibraryNotice(
    val id: String,
    val name: String,
    val version: String,
    val spdxLicense: String,
    val owner: String,
    val purpose: String
)

/**
 * Single source of truth for all runtime third-party Android libraries and bundled fonts
 * packaged inside Coconut. Matches gradle/libs.versions.toml and root THIRD_PARTY_NOTICES.md.
 */
object ThirdPartyLicenseRegistry {
    val runtimeNotices: List<ThirdPartyLibraryNotice> = listOf(
        ThirdPartyLibraryNotice(
            id = "androidx_core_ktx",
            name = "AndroidX Core KTX",
            version = "1.16.0",
            spdxLicense = "Apache-2.0",
            owner = "Android Open Source Project",
            purpose = "Android platform compatibility helpers and foreground service utilities"
        ),
        ThirdPartyLibraryNotice(
            id = "androidx_lifecycle",
            name = "AndroidX Lifecycle (Runtime / Compose / ViewModel)",
            version = "2.9.0",
            spdxLicense = "Apache-2.0",
            owner = "Android Open Source Project",
            purpose = "Lifecycle-aware state collection and MVVM ViewModel state hosting"
        ),
        ThirdPartyLibraryNotice(
            id = "androidx_activity_compose",
            name = "AndroidX Activity Compose",
            version = "1.10.1",
            spdxLicense = "Apache-2.0",
            owner = "Android Open Source Project",
            purpose = "Edge-to-edge activity host and ActivityResult launchers"
        ),
        ThirdPartyLibraryNotice(
            id = "compose_bom",
            name = "Jetpack Compose BOM (UI, Graphics, Material 3, Icons)",
            version = "2025.05.00",
            spdxLicense = "Apache-2.0",
            owner = "Android Open Source Project",
            purpose = "Declarative Material 3 user interface and adaptive layout system"
        ),
        ThirdPartyLibraryNotice(
            id = "androidx_navigation_compose",
            name = "AndroidX Navigation Compose",
            version = "2.9.0",
            spdxLicense = "Apache-2.0",
            owner = "Android Open Source Project",
            purpose = "Type-safe @Serializable navigation routing across Coconut workspaces"
        ),
        ThirdPartyLibraryNotice(
            id = "androidx_datastore",
            name = "AndroidX DataStore Preferences",
            version = "1.1.4",
            spdxLicense = "Apache-2.0",
            owner = "Android Open Source Project",
            purpose = "Local non-secret preference, allowlist, SAF URI, and QA checklist persistence"
        ),
        ThirdPartyLibraryNotice(
            id = "kotlinx_coroutines",
            name = "Kotlin Coroutines Android",
            version = "1.10.2",
            spdxLicense = "Apache-2.0",
            owner = "JetBrains s.r.o.",
            purpose = "Structured asynchronous execution off the main UI thread"
        ),
        ThirdPartyLibraryNotice(
            id = "kotlinx_serialization",
            name = "Kotlinx Serialization JSON",
            version = "1.8.1",
            spdxLicense = "Apache-2.0",
            owner = "JetBrains s.r.o.",
            purpose = "Deterministic MARK 33 Protocol v1 JSON encoding and diagnostic report export"
        ),
        ThirdPartyLibraryNotice(
            id = "zxing_core",
            name = "ZXing Core",
            version = "3.5.3",
            spdxLicense = "Apache-2.0",
            owner = "ZXing Authors",
            purpose = "Pure-JVM local QR matrix generation for 120-second pairing offers"
        ),
        ThirdPartyLibraryNotice(
            id = "androidx_camerax",
            name = "AndroidX CameraX (Core, Camera2, Lifecycle, Video, View)",
            version = "1.4.2",
            spdxLicense = "Apache-2.0",
            owner = "Android Open Source Project",
            purpose = "Consented foreground-only photo and video capture with automatic stop on background"
        ),
        ThirdPartyLibraryNotice(
            id = "font_space_grotesk",
            name = "Space Grotesk Font",
            version = "Bundled TTF",
            spdxLicense = "OFL-1.1",
            owner = "Florian Karsten",
            purpose = "Bundled display and UI sans-serif typography"
        ),
        ThirdPartyLibraryNotice(
            id = "font_jetbrains_mono",
            name = "JetBrains Mono Font",
            version = "Bundled TTF",
            spdxLicense = "OFL-1.1",
            owner = "JetBrains s.r.o.",
            purpose = "Bundled monospace typography for fingerprints, ADB commands, and JSON envelopes"
        )
    )

    val allowedSpdxLicenses: Set<String> = setOf("Apache-2.0", "OFL-1.1", "EPL-1.0", "MIT", "BSD-3-Clause")

    fun allLicensesAudited(): Boolean =
        runtimeNotices.isNotEmpty() && runtimeNotices.all { it.spdxLicense in allowedSpdxLicenses }
}
