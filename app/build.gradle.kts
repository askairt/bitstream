import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    // Repository manifests (Repository, SitePlugin, RepositoryData) are @Serializable
    // and parsed with kotlinx.serialization. Without this plugin their serializers
    // were never generated, so every repository import failed at decode time.
    alias(libs.plugins.kotlin.serialization)
}

val jvmTarget = JvmTarget.fromTarget(libs.versions.jvmTarget.get())

// Sign-in credentials for external trackers are never committed. They are read
// from local.properties (gitignored), a -P property, or the environment, and
// baked into BuildConfig. An empty value makes the app report "not configured"
// instead of hiding the feature or crashing.
val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) runCatching { file.inputStream().use { load(it) } }
}

fun buildSecret(name: String): String {
    val raw = listOf(
        project.findProperty(name) as String?,
        localProps.getProperty(name),
        System.getenv(name)
    ).firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty()
    return raw.replace("\\", "\\\\").replace("\"", "\\\"")
}

android {
    namespace = "com.bitstream.app"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.bitstream.app"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = (findProperty("bitstreamVersionCode") as String?)?.toInt()
            ?: libs.versions.versionCode.get().toInt()
        versionName = (findProperty("bitstreamVersion") as String?)
            ?: libs.versions.versionName.get()

        // Trakt OAuth client id (register an app at https://app.trakt.tv/settings/apps).
        // Trakt issues no client secret to normal apps; the device flow needs only
        // this public id.
        buildConfigField("String", "TRAKT_CLIENT_ID", "\"${buildSecret("traktClientId")}\"")

        // The tamper guard is native code, built only for the ABIs we ship.
        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a")
        }
        externalNativeBuild {
            cmake {
                arguments.add("-DANDROID_STL=c++_static")
                // Per-build, XOR-obfuscated classes*.dex digest supplied by
                // scripts/build.sh on release builds.
                val guardDexRef = (findProperty("guardDexRef") as String?)?.trim().orEmpty()
                if (guardDexRef.isNotEmpty()) {
                    arguments.add("-DGUARD_DEX_REF=$guardDexRef")
                }
            }
        }
    }

    ndkVersion = "27.3.13750724"

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(jvmTarget.target)
        targetCompatibility = JavaVersion.toVersion(jvmTarget.target)
    }

    java {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(libs.versions.jdkToolchain.get()))
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Drop the META-INF/version-control-info.textproto entry AGP embeds by
    // default. It leaks the git revision to anyone who unzips the APK and gives
    // Play Protect's heuristics an extra "instrumented build" signal.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    lint {
        // media3 marks its download and offline APIs with androidx's UnstableApi.
        // That marker is advisory here (the Kotlin compiler does not enforce it)
        // and the usages follow the media3 samples, so this check only drowns out
        // the defects lint is actually useful for.
        disable += "UnsafeOptInUsageError"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    // Test builds pass -PbitstreamUniversalOnly=true to produce a single universal
    // APK (one file, faster to upload); release builds keep the per-ABI variants.
    val universalOnly = (findProperty("bitstreamUniversalOnly") as String?)?.toBoolean() == true

    // One APK per ABI plus a universal APK, so 32-bit and 64-bit devices download
    // only what they need. build.sh renames/signs each output; the in-app updater
    // picks the asset matching Build.SUPPORTED_ABIS (falling back to universal).
    splits {
        abi {
            isEnable = !universalOnly
            reset()
            include("armeabi-v7a", "arm64-v8a")
            isUniversalApk = true
        }
    }
}

dependencies {
    implementation(libs.core.ktx)
    implementation(libs.core.splashscreen)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)

    implementation(libs.compose.runtime)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    // Artwork-driven accent for the detail page.
    implementation(libs.palette.ktx)

    // Background checks (new-episode notifications)
    implementation(libs.work.runtime.ktx)

    // Engine: CloudStream extension API (providers, extractors, http)
    implementation(project(":library"))
    implementation(libs.nicehttp)
    implementation(libs.okhttp.dnsoverhttps)
    implementation(libs.jackson.module.kotlin)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)

    // Player
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui)
    implementation(libs.media3.common)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.exoplayer.dash)
    implementation(libs.media3.datasource.okhttp)
    // Optional GPU frame interpolation (Smooth motion). See docs/smooth-motion.md.
    implementation(libs.smoothmotion.media3)
    implementation(libs.smoothmotion.ui)

    // The subtitle format detection and cue timing are plain JVM code, so they
    // are pinned by unit tests instead of only by hand on a device.
    testImplementation(libs.junit)
}