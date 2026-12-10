import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

/**
 * Release signing is optional and driven purely by environment variables, so the same
 * build script works locally and in CI without ever committing a keystore:
 *
 *   OFFLINE_MUSIC_KEYSTORE_FILE       path to the .keystore / .jks file
 *   OFFLINE_MUSIC_KEYSTORE_PASSWORD   keystore password
 *   OFFLINE_MUSIC_KEY_ALIAS           key alias inside the keystore
 *   OFFLINE_MUSIC_KEY_PASSWORD        password of that key
 *
 * When they are absent, `assembleRelease` still runs but yields an *unsigned* APK
 * (not installable). Use `assembleDebug` for a directly installable build instead —
 * it is signed with the auto-generated debug key.
 */
/**
 * CI (`.github/workflows/build-apk.yml`) passes the GitHub Actions run number here, so every
 * build gets a distinct versionCode and a visible build number, e.g. "1.4.0 (build 42)". Local
 * builds without the variable stay at versionCode 1 / plain "1.4.0".
 */
val ciBuildNumber: Int? = System.getenv("MUSIC_BUILD_NUMBER")?.trim()?.toIntOrNull()?.takeIf { it > 0 }
val buildSuffix: String = ciBuildNumber?.let { " (build $it)" } ?: ""

val releaseKeystore: File? = System.getenv("OFFLINE_MUSIC_KEYSTORE_FILE")
    ?.takeIf { it.isNotBlank() }
    ?.let { File(it) }
    ?.takeIf { it.isFile }

android {
    namespace = "com.offlinemusic.player"
    // Android 17 (API 37). AGP 9 resolves this to the "platforms;android-37.0" package.
    compileSdk = 37

    defaultConfig {
        applicationId = "com.offlinemusic.player"
        minSdk = 26
        targetSdk = 37
        versionCode = ciBuildNumber ?: 1
        versionName = "1.4.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        val keystore = releaseKeystore
        if (keystore != null) {
            create("release") {
                storeFile = keystore
                storePassword = System.getenv("OFFLINE_MUSIC_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("OFFLINE_MUSIC_KEY_ALIAS")
                keyPassword = System.getenv("OFFLINE_MUSIC_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            versionNameSuffix = buildSuffix
            // R8: shrink + optimise + obfuscate. Library keep rules live in proguard-rules.pro.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (releaseKeystore != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            versionNameSuffix = buildSuffix
            // Same shrinking as release (≈15 MB → much smaller APK) but WITHOUT renaming, so
            // crash-reporter stack traces stay readable. See proguard-rules-debug.pro.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
                "proguard-rules-debug.pro"
            )
            // Keep the same applicationId so MediaStore URIs / playlists stay stable.
            // With the signing secrets present, this published APK is signed with the project's
            // own key as well — the same key for every build, so a new version installs over the
            // installed one. Without them it falls back to the runner's debug key, which is not
            // stable (see build-apk.yml).
            if (releaseKeystore != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    testOptions {
        unitTests {
            // android.jar is a stub on the JVM: return defaults instead of throwing "Stub!".
            isReturnDefaultValues = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    // NOTE: screenOrientation is intentionally NOT locked in the manifest.
    // Android 17 ignores orientation locks on large screens / App Bubbles;
    // the Compose layout below is responsive (WindowSizeClass-friendly,
    // no fixed orientation) for phones, split-screen and floating windows.
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

logger.lifecycle(
    "Music: release signing " +
        if (releaseKeystore != null) "CONFIGURED (${releaseKeystore.name})" else "not configured (debug builds only)"
)

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.coil.compose)
    // Palette API: dominant/vibrant colours from the playing track's artwork drive the
    // ambient glass background (ui/theme/GlassTheme.kt).
    implementation(libs.androidx.palette.ktx)
    implementation(libs.kotlinx.coroutines.android)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.tooling.preview)

    // JVM unit tests (app/src/test): pure logic only — LRC parsing, title clean-up, playlist
    // sort key, queue-store codec, duration/size labels. `org.json` is the real implementation
    // of what android.jar only stubs.
    testImplementation(libs.kotlin.test)
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
