package com.vutheanh.gameemuandroid.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test

private const val TARGET = "com.vutheanh.gameemuandroid.dev.perf"

private fun prepareStartup(home: Boolean): String {
    val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    val receiver = "com.vutheanh.gameemuandroid.benchmark.StartupSetupReceiver"
    val result = device.executeShellCommand("am broadcast --user current --include-stopped-packages -n $TARGET/$receiver --ez home $home")
    check("result=-1" in result) { "Could not prepare onboarding state" }
    device.executeShellCommand("am force-stop --user current $TARGET")
    val games = InstrumentationRegistry.getArguments().getString("librarySize", "0").toInt()
    return if (home) "startup_home_$games" else "startup_intro"
}

private fun MacrobenchmarkScope.launchUntilReady(tag: String) {
    startActivityAndWait()
    check(device.wait(Until.hasObject(By.res(tag)), 15_000)) { "Expected $tag; check librarySize and app state" }
}

class StartupProfile {
    @get:Rule val profile = BaselineProfileRule()

    @Test fun collectIntro() = collect(home = false)

    @Test fun collectHome() = collect(home = true)

    private fun collect(home: Boolean) {
        val tag = prepareStartup(home)
        profile.collect(packageName = TARGET, includeInStartupProfile = true) {
            pressHome()
            launchUntilReady(tag)
        }
    }
}

class StartupBenchmark {
    @get:Rule val benchmark = MacrobenchmarkRule()

    @Test fun introWithoutProfile() = coldStart(false, CompilationMode.None())

    @Test fun introWithProfile() = coldStart(false, CompilationMode.Partial(BaselineProfileMode.Require))

    @Test fun homeWithoutProfile() = coldStart(true, CompilationMode.None())

    @Test fun homeWithProfile() = coldStart(true, CompilationMode.Partial(BaselineProfileMode.Require))

    private fun coldStart(home: Boolean, compilation: CompilationMode) {
        val tag = prepareStartup(home)
        benchmark.measureRepeated(
            packageName = TARGET,
            metrics = listOf(StartupTimingMetric()),
            compilationMode = compilation,
            startupMode = StartupMode.COLD,
            iterations = 10,
            setupBlock = { pressHome() }
        ) {
            launchUntilReady(tag)
        }
    }
}
