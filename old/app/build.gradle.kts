plugins {
    id("clipra.android.application")
    id("clipra.android.compose")
    id("clipra.hilt")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// The version (#78) comes from the release tag: the release workflow passes v1.2.3 as
// clipraVersion=1.2.3, which gives versionName 1.2.3 and versionCode 10203, so every release goes
// up. Other builds take it from version.txt, raised by 0.0.1 for every APK the user gets.
val clipraVersion = providers.gradleProperty("clipraVersion").orNull?.trim()
    ?: providers.fileContents(
        rootProject.layout.projectDirectory.file("version.txt"),
    ).asText.get().trim()
val (versionMajor, versionMinor, versionPatch) =
    Regex("""(\d{1,3})\.(\d{1,2})\.(\d{1,2})""").matchEntire(clipraVersion)
        ?.destructured?.toList()?.map(String::toInt)
        ?: error("clipraVersion is major.minor.patch, minor and patch below 100: $clipraVersion")

// The upload key (#78): Play checks it on every upload and signs the app with the app signing
// key it keeps. Set clipraUploadKeystore (the keystore file), clipraUploadKeystorePassword,
// clipraUploadKeyAlias and clipraUploadKeyPassword like the other keys
// (docs/release/publishing.md).
fun secret(name: String) = providers.gradleProperty(name).orNull.orEmpty()
val uploadKeystore = secret("clipraUploadKeystore").trim()

android {
    namespace = "tech.idct.clipra"

    defaultConfig {
        applicationId = "app.cosmos.editor"
        versionCode = versionMajor * 10_000 + versionMinor * 100 + versionPatch
        versionName = clipraVersion
        ndk {
            // Release builds ship arm64-v8a only (docs/architecture.md, section 1).
            abiFilters += "arm64-v8a"
        }
    }

    signingConfigs {
        if (uploadKeystore.isNotEmpty()) {
            create("upload") {
                storeFile = file(uploadKeystore)
                storePassword = secret("clipraUploadKeystorePassword")
                keyAlias = secret("clipraUploadKeyAlias")
                keyPassword = secret("clipraUploadKeyPassword")
            }
        }
    }

    buildTypes {
        // Cosmos Test, beside the user's Cosmos on the phone: tests never touch the user's projects.
        debug {
            applicationIdSuffix = ".test"
            // The emulators we develop on are x86_64.
            ndk {
                abiFilters += "x86_64"
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.findByName("upload")
            // The native libraries' symbols go into the bundle, so Play shows readable native
            // crashes (whisper.cpp, RNNoise).
            ndk {
                debugSymbolLevel = "SYMBOL_TABLE"
            }
        }
        // Release as it ships, but signed with the debug key, so the benchmarks (#77) measure what
        // users run, on any phone. Profileable too (src/smoke/AndroidManifest.xml), as Android 10
        // and 11 require.
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            applicationIdSuffix = ".test"
            // Readable names, so the baseline profile recorded on it applies to the release build;
            // R8 renames the profile's entries when it obfuscates the release.
            proguardFile("benchmark-rules.pro")
            // And the emulators, for trying the benchmarks out.
            ndk {
                abiFilters += "x86_64"
            }
        }
        // The user's Cosmos: as fast as the benchmark build, without its test entry.
        create("daily") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            // Readable names in a crash.
            proguardFile("benchmark-rules.pro")
        }
    }

    // The phone test (scripts/phone/smoke.sh) and what it opens, the test app's name and grey icon: never
    // in the daily or the release build.
    sourceSets {
        listOf("debug", "benchmark").forEach {
            getByName(it) {
                kotlin.directories.add("src/smoke/kotlin")
                res.directories.add("src/smoke/res")
                manifest.srcFile("src/smoke/AndroidManifest.xml")
            }
        }
    }

    buildFeatures {
        buildConfig = true
    }

    // Android 13 and later list Clipra's languages on the system's per-app language page (#337).
    // The locale config is made from the values-* folders; res/resources.properties says that
    // the folders without a language qualifier are English.
    androidResources {
        generateLocaleConfig = true
    }

    // Robolectric reads the merged manifest (#338).
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:data"))
    implementation(project(":core:engine"))
    implementation(project(":feature:home"))
    implementation(project(":feature:editor"))
    implementation(project(":feature:effects"))
    implementation(project(":feature:text"))
    implementation(project(":feature:captions"))
    implementation(project(":feature:audio"))
    implementation(project(":feature:export"))
    implementation(project(":feature:models"))
    implementation(project(":feature:settings"))

    implementation(libs.androidx.activity.compose)
    // The app's own language (#337): AppCompatDelegate.setApplicationLocales applies it to the
    // activity on every Android version this app runs on.
    implementation(libs.androidx.appcompat)
    // Installs the baseline profile (#77) so startup and the editor are compiled ahead of time.
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    // Reading a share (#338) and the share sheet's match against the manifest.
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.ext.junit)
    // The export notification's tap, through the real activity (#431).
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.runner)
    // Compose UI test brings Espresso 3.5, which fails on Android 16 and later.
    testImplementation(libs.androidx.test.espresso.core)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4.accessibility)
    // Compose UI test brings Espresso 3.5, which fails on Android 16 and later.
    androidTestImplementation(libs.androidx.test.espresso.core)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// A release ships only signed with the upload key.
val checkReleaseSigning = tasks.register("checkReleaseSigning") {
    val keystore = uploadKeystore.takeIf { it.isNotEmpty() }?.let { file(it) }
    val passwords = listOf(
        "clipraUploadKeystorePassword",
        "clipraUploadKeyAlias",
        "clipraUploadKeyPassword",
    ).filter { secret(it).isEmpty() }
    doLast {
        check(keystore != null) { "Set clipraUploadKeystore (the upload key) to build a release" }
        check(keystore.isFile) { "The upload keystore $keystore is not there" }
        check(passwords.isEmpty()) { "Set ${passwords.joinToString()} to build a release" }
    }
}
tasks.configureEach {
    if (name == "preReleaseBuild") {
        dependsOn(checkReleaseSigning)
    }
}
