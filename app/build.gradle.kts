import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

/**
 * Release signing material, from `key.properties` at the repo root or the matching env vars.
 *
 * Both are outside version control (see .gitignore), so the keystore and its passwords never land in
 * the repository. A clone without them still builds — the release APK just comes out unsigned.
 */
val releaseKeystore = Properties().apply {
    val f = rootProject.file("key.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun signingValue(key: String, env: String): String? =
    releaseKeystore.getProperty(key) ?: System.getenv(env)

android {
    namespace = "nl.linkedtoday.pixellight"
    // Match the F-Droid build recipe even when a newer Android 37 minor SDK is installed locally.
    compileSdk { version = release(37) { minorApiLevel = 0 } }

    defaultConfig {
        applicationId = "nl.linkedtoday.pixellight"
        // HiLight is a Pixel 11 / Android 17 feature. Keeping this floor aligned with the
        // supported hardware prevents installation on devices the renderer cannot support.
        minSdk = 37
        targetSdk = 37
        versionCode = providers.gradleProperty("pixelight.versionCode").get().toInt()
        versionName = providers.gradleProperty("pixelight.versionName").get()
    }

    signingConfigs {
        create("release") {
            val store = signingValue("storeFile", "PIXELIGHT_STORE_FILE")
            if (store != null) {
                storeFile = file(store)
                storePassword = signingValue("storePassword", "PIXELIGHT_STORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "PIXELIGHT_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "PIXELIGHT_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }
            // Public APKs use the permanent release certificate when signing material is present
            // and remain non-debuggable. The stable certificate enables future in-place updates;
            // Play Protect reputation checks are separate and are not guaranteed by signing alone.
            signingConfig = signingConfigs.getByName("release").takeIf {
                it.storeFile != null && !providers.gradleProperty("pixelight.unsigned").isPresent
            }
        }
    }

    buildFeatures {
        compose = true
        aidl = true
        buildConfig = true
    }

    sourceSets {
        // The renderer core is shared with the adb host, which is compiled separately into a dex by
        // scripts/build-helper.sh. Including it here also means AdbHelper ships inside the APK, so
        // the adb command can run straight out of the installed app with nothing to push.
        getByName("main").java.directories.add("../core/src")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.08.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.core:core-ktx:1.19.0")
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    testImplementation("junit:junit:4.13.2")
    // Android's org.json methods are framework stubs in local JVM tests; this supplies the real
    // implementation for preference/state round-trip tests and is not packaged in the APK.
    testImplementation("org.json:json:20240303")
}

// Linux CI always exercises the full suite, including host process and lock tests.
tasks.withType<Test>().configureEach {
    if (System.getProperty("os.name") != "Linux") {
        useJUnit { excludeCategories("nl.linkedtoday.pixellight.LinuxHost") }
        doFirst { logger.lifecycle("LinuxHost tests run separately on Linux CI") }
    }
}
