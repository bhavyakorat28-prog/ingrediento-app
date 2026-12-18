// The :baselineprofile module. NOT part of the app people install.
//
// A Baseline Profile is a list of "hot" code (start-up, scrolling). Android prepares that code
// when the app is installed, so the first start and first scroll are smoother.
// The list is saved in app/src/release/generated/baselineProfiles and packed into every release
// build by itself. Make it again only after big screen changes (emulator running):
//     gradlew.bat :app:generateBaselineProfile
plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "com.bhavyakorat.ingrediento.baselineprofile"
    compileSdk {
        version = release(37)
    }
    defaultConfig {
        minSdk = 28   // the tool needs Android 9+; the app itself still runs on Android 8 (26)
        targetSdk = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // We measure on an emulator: numbers are only good for comparing, not exact.
        testInstrumentationRunnerArguments["androidx.benchmark.suppressErrors"] = "EMULATOR"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    targetProjectPath = ":app"
}

baselineProfile {
    useConnectedDevices = true
}

dependencies {
    implementation(libs.androidx.junit)
    implementation(libs.androidx.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
}
