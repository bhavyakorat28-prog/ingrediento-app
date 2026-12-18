package com.bhavyakorat.ingrediento.baselineprofile

/*
 * Drives the real app like a finger would, for two jobs:
 *  - BaselineProfileGenerator RECORDS which code runs (the Baseline Profile).
 *  - SpeedBenchmark MEASURES start-up time, with and without the profile.
 *    (Scrolling is not measured here: the Android 17 emulator gave no frame numbers.)
 * It only looks: it never saves, edits or deletes anything in the app.
 */

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val APP = "com.bhavyakorat.ingrediento"

private fun MacrobenchmarkScope.openKitchen() {
    startActivityAndWait()
    waitForTiles()
}

private fun MacrobenchmarkScope.waitForTiles() {
    // Tiles are the only tickable things besides the staples switch: wait until they are there.
    check(device.wait(Until.hasObject(By.checkable(true)), 10_000)) { "Kitchen did not load" }
    device.waitForIdle()
}

/** Scrolls by coordinates: works in every language and on every screen. */
private fun MacrobenchmarkScope.scrollDownAndUp() {
    val x = device.displayWidth / 2
    val low = device.displayHeight * 7 / 10
    val high = device.displayHeight * 4 / 10
    repeat(3) { device.swipe(x, low, x, high, 12); device.waitForIdle() }
    repeat(3) { device.swipe(x, high, x, low, 12); device.waitForIdle() }
}

/** Bottom bar: 0 = Kitchen, 1 = Saved, 2 = Studio. */
private fun MacrobenchmarkScope.openTab(index: Int) {
    device.click(device.displayWidth * (2 * index + 1) / 6, device.displayHeight * 92 / 100)
    device.waitForIdle()
}

@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = APP, includeInStartupProfile = true) {
        pressHome()
        killProcess()
        // Not startActivityAndWait(): on the Android 17 emulator it sometimes reports
        // "Unable to confirm activity launch". For recording, waiting for the tiles is enough.
        device.executeShellCommand("am start -W -n $APP/.MainActivity")
        waitForTiles()
        scrollDownAndUp()
        openTab(2)
        scrollDownAndUp()
        // Open a recipe from Studio's list and scroll it.
        device.click(device.displayWidth / 2, device.displayHeight * 75 / 100)
        device.waitForIdle()
        scrollDownAndUp()
        device.pressBack()
        device.waitForIdle()
        openTab(1)
        openTab(0)
    }
}

@RunWith(AndroidJUnit4::class)
class SpeedBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test fun startWithoutProfile() = start(CompilationMode.None())
    @Test fun startWithProfile() = start(CompilationMode.Partial(BaselineProfileMode.Require))

    private fun start(mode: CompilationMode) = rule.measureRepeated(
        packageName = APP,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = mode,
        startupMode = StartupMode.COLD,
        iterations = 8,
        setupBlock = { pressHome() },
    ) { openKitchen() }
}
