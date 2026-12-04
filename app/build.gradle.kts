plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.example.gymtracker"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.gymtracker"
        minSdk = 31
        targetSdk = 37
        versionCode = 12
        versionName = "2.10"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // Deliberately public: the key and both passwords are in the repo, so anyone can
        // build an APK that installs over — and updates — a GitHub release. That also means
        // anyone can sign one, so it proves nothing about who built a given APK. Never use
        // it for Play.
        create("githubPublicRelease") {
            storeFile = rootProject.file("github-public-release.jks")
            storePassword = "github-public-release"
            keyAlias = "github-public-release"
            keyPassword = "github-public-release"
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("githubPublicRelease")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // A universal APK keeps every ABI in base.apk for the life of the install, but a
            // device only loads its own. Dropping the x86 pair costs no phone anything (it rules
            // out x86_64 Chromebooks). Debug keeps every ABI, so emulators are unaffected.
            ndk {
                abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    sourceSets {
        getByName("androidTest").assets.directories.add("$projectDir/schemas")
    }
    // androidx and material3 ship their strings in ~80 locales. resources.arsc stays uncompressed
    // on targetSdk >= 30, so every byte trimmed comes off the download and the disk. The app is
    // English-only; a non-English phone gets English system chrome (date picker, "Dismiss").
    androidResources {
        localeFilters += listOf("en")
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            // Build metadata nothing reads at runtime: androidx version markers, the R8 rule
            // archive, the coroutines debug agent, Kotlin tooling metadata.
            excludes += "/META-INF/*.version"
            excludes += "/META-INF/com.android.tools/**"
            excludes += "/DebugProbesKt.bin"
            excludes += "/kotlin-tooling-metadata.json"
        }
    }
}

ksp {
    // Room writes each schema version here; MigrationTestHelper reads them from androidTest assets.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    // Foodprint's design system: Manrope + Inter (downloadable, zero APK cost), Lucide icons,
    // and Haze for the frosted tab bar.
    implementation(libs.lucide.icons)
    implementation(libs.haze)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.room.testing)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
