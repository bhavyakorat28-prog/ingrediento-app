// Build file for the app module. "plugins" = extra build tools; "dependencies" = libraries.
// Library versions live in gradle/libs.versions.toml (the version catalog).
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)        // Jetpack Compose compiler
    alias(libs.plugins.kotlin.serialization)  // lets Kotlin read/write JSON (recipes.json)
    alias(libs.plugins.ksp)                   // generates Room database code at build time
    alias(libs.plugins.baselineprofile)       // packs the Baseline Profile (faster start) into the release app
}

android {
    namespace = "com.bhavyakorat.ingrediento"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.bhavyakorat.ingrediento"
        minSdk = 26
        targetSdk = 37
        // versionName is what people see ("Version 1.0.0" when the app opens).
        // versionCode must go up by 1 for every APK you give out, or phones refuse the update.
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                // R8 removes unused code and makes the app smaller and faster. It must look at the WHOLE
                // app: limited to some packages (packageScope) the release app crashed on start.
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    // Unit tests may use the app's real texts, colours and manifest (AccessibilityTest draws screens).
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

// The app version that RECORDS the Baseline Profile must keep its real class names. With R8 on,
// the profile was full of scrambled names ("La91;") that match nothing in the next build.
androidComponents {
    finalizeDsl { android ->
        android.buildTypes.findByName("nonMinifiedRelease")?.optimization?.enable = false
    }
}

// Which classes never change (see the file): lets Compose skip useless redraws.
composeCompiler {
    stabilityConfigurationFiles.add(layout.projectDirectory.file("compose_stability.conf"))
}

// Room writes a JSON description of the database here. Useful later for database upgrades.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // Compose (UI)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.appcompat)   // per-app language (English / हिंदी / ગુજરાતી)

    // ViewModel, lifecycle, navigation
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    // Data: Room database, DataStore settings, JSON
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)

    // Speed: the Baseline Profile, made by the :baselineprofile module (see its file for how).
    implementation(libs.androidx.profileinstaller)
    baselineProfile(project(":baselineprofile"))

    // Tests
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)        // real Room database inside unit tests
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4) // draws screens inside unit tests (AccessibilityTest)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}