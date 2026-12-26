plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val legacyDebugKeystore = rootProject.file("debug.keystore")

val releaseStoreFilePath = System.getenv("COCONUT_RELEASE_STORE_FILE")?.takeIf { it.isNotBlank() }
val releaseStorePassword = System.getenv("COCONUT_RELEASE_STORE_PASSWORD")?.takeIf { it.isNotBlank() }
val releaseKeyAlias = System.getenv("COCONUT_RELEASE_KEY_ALIAS")?.takeIf { it.isNotBlank() }
val releaseKeyPassword = System.getenv("COCONUT_RELEASE_KEY_PASSWORD")?.takeIf { it.isNotBlank() }
val releaseSigningValues = listOf(releaseStoreFilePath, releaseStorePassword, releaseKeyAlias, releaseKeyPassword)
val releaseSigningStarted = releaseSigningValues.any { !it.isNullOrBlank() }
val releaseSigningReady = releaseSigningValues.all { !it.isNullOrBlank() }

if (releaseSigningStarted && !releaseSigningReady) {
    throw GradleException(
        "Incomplete Coconut release signing environment. Set COCONUT_RELEASE_STORE_FILE, " +
            "COCONUT_RELEASE_STORE_PASSWORD, COCONUT_RELEASE_KEY_ALIAS and " +
            "COCONUT_RELEASE_KEY_PASSWORD together, or leave all four unset for an unsigned candidate."
    )
}
val releaseStoreFile = releaseStoreFilePath?.let { rootProject.file(it) }
if (releaseSigningReady && releaseStoreFile?.isFile != true) {
    throw GradleException("COCONUT_RELEASE_STORE_FILE must point to an existing keystore file.")
}

android {
    namespace = "com.mark33.coconut"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.aistudio.coconut.m33kvt"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "0.8.0-rc1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (legacyDebugKeystore.isFile) {
            create("ownerDebug") {
                storeFile = legacyDebugKeystore
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
        if (releaseSigningReady) {
            create("ownerRelease") {
                storeFile = releaseStoreFile!!
                storePassword = releaseStorePassword!!
                keyAlias = releaseKeyAlias!!
                keyPassword = releaseKeyPassword!!
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (releaseSigningReady) {
                signingConfig = signingConfigs.getByName("ownerRelease")
            }
        }
        debug {
            if (legacyDebugKeystore.isFile) {
                signingConfig = signingConfigs.getByName("ownerDebug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.zxing.core)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.video)
    implementation(libs.androidx.camera.view)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
    // testImplementation(libs.robolectric)
    // testImplementation(libs.androidx.test.core.ktx)
    testImplementation(libs.kotlinx.coroutines.test)
}
