/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
import java.net.URI
import java.security.MessageDigest
import java.time.Duration
import kotlin.random.Random

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose)
    alias(libs.plugins.compose.compiler)
    application
    id("campfire-style")
}

dependencies {
    implementation(project(":app:di"))
    implementation(project(":data:model"))
    implementation(project(":data:repository:api"))
    implementation(project(":domain:api"))
    implementation(project(":libs:metronome:api"))
    // The promo video's music is the backing the app plays, mixed by its engine into a file instead of a speaker.
    implementation(project(":libs:metronome:implementation"))
    implementation(project(":presentation:music"))
    implementation(project(":presentation:shell"))
    // The shots and tests drive screens by their state, which lives in the features.
    implementation(project(":presentation:feature-audience"))
    implementation(project(":presentation:feature-chords"))
    implementation(project(":presentation:feature-editor"))
    implementation(project(":presentation:feature-export"))
    implementation(project(":presentation:feature-import-report"))
    implementation(project(":presentation:feature-lookup"))
    implementation(project(":presentation:feature-metronome"))
    implementation(project(":presentation:feature-onboarding"))
    implementation(project(":presentation:feature-scales"))
    implementation(project(":presentation:feature-setlists"))
    implementation(project(":presentation:feature-shortcuts"))
    implementation(project(":presentation:feature-song-details"))
    implementation(project(":presentation:feature-songs"))
    implementation(project(":presentation:feature-spread-the-word"))
    implementation(project(":presentation:feature-tuner"))
    implementation(project(":presentation:feature-widget"))
    implementation(project(":libs:tuner:api"))
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.coil.compose)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.koin.compose.viewmodel)
    implementation(libs.kotlin.coroutines.swing)
    implementation(libs.kotlin.serialization.json)
    testImplementation(kotlin("test"))
    testImplementation(project(":data:formats"))
    testImplementation(project(":libs:audio-session"))
    testImplementation(project(":libs:chord-sheet"))
    testImplementation(project(":libs:midi:testing"))
    testImplementation(project(":libs:testing"))
    testImplementation(project(":libs:tuner:implementation"))
    testImplementation(project(":data:source:local:api"))
    testImplementation(project(":presentation:testing"))
    testImplementation(libs.androidx.navigation3.ui)
    // A test reads the app's own color schemes (a screen's background, which a halo tints).
    testImplementation(libs.compose.material3)
    testImplementation(libs.compose.ui.test)
    testImplementation(libs.kotlin.coroutines.test)
    testRuntimeOnly(libs.junit.platformLauncher)
}

kotlin {
    jvmToolchain(libs.versions.jvmTarget.get().toInt())
}

// The tool is a friend of :presentation and every module it is split into, so a shot can reach the state the screens
// keep internal (a list's scroll position, the filter's codes) rather than the app's API being widened for a tool no
// build ships; and of the click's engine, whose mixed samples the promo video's music is written from.
// The tests are friends of the tuner's engine and the audio session too, which they run over outputs of their own.
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile>().configureEach {
    val friendDirectories = listOf("presentation", "libs/audio-session", "libs/metronome/implementation", "libs/tuner/implementation").map { rootProject.file(it).invariantSeparatorsPath + "/" }
    val friends = configurations.testCompileClasspath.map { classpath -> classpath.files.filter { file -> friendDirectories.any(file.invariantSeparatorsPath::startsWith) } }
    compilerOptions.freeCompilerArgs.addAll(friends.map { files -> files.map { "-Xfriend-paths=${it.absolutePath}" } })
}

application {
    mainClass = "com.pandulapeter.campfire.screenshots.MainKt"
}

/**
 * The fonts the other platforms draw their system chrome in (the status bar, the title bar), none of which a Mac has:
 * Roboto for the Android and ChromeOS shots, and for the Windows ones Open Sans, the closest open relative of Segoe UI
 * (the two share their designer), which the license keeps on Windows. The app itself is set in the fonts it bundles.
 * Both may be redistributed, but nothing needs them but this tool, so they are fetched into the build folder rather
 * than committed.
 *
 * Each is pinned to a commit of its repository and checked against its SHA-256, so that a font changed upstream never
 * lays the text of two retakes out differently, and an error page is never taken for a font. These are the files the
 * published shots were rendered with. Updating one is a new commit in its address and a new checksum here, which is
 * also what makes the task download it again.
 */
val fonts: Provider<Directory> = layout.buildDirectory.dir("fonts")
val downloadFonts = tasks.register("downloadFonts") {
    val fontSources = mapOf(
        "Roboto.ttf" to Pair(
            "https://raw.githubusercontent.com/google/fonts/5e8a3ba899557829a76cfdac30fa512bda91d7ca/ofl/roboto/Roboto%5Bwdth,wght%5D.ttf",
            "d7598e12c5dbef095ff8272cfc55da0250bd07fbdecbac8a530b9b277872a134",
        ),
        "OpenSans.ttf" to Pair(
            "https://raw.githubusercontent.com/google/fonts/5e8a3ba899557829a76cfdac30fa512bda91d7ca/ofl/opensans/OpenSans%5Bwdth,wght%5D.ttf",
            "36643644f318a812aab2d2ed3bb98f8cf0872527f835fe9398d95fe6b9adb878",
        ),
    )
    val fontDirectory = fonts
    inputs.property("fonts", fontSources.toString())
    outputs.dir(fontDirectory)
    doLast {
        val directory = fontDirectory.get().asFile.apply { mkdirs() }
        fontSources.forEach { (name, source) ->
            val (url, expected) = source
            val bytes = URI(url).toURL().openStream().use { it.readBytes() }
            val actual = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            if (actual != expected) throw GradleException("$name from $url has SHA-256 $actual, expected $expected")
            File(directory, name).writeBytes(bytes)
        }
    }
}

/**
 * The UI tests that take longest, a little over half of the whole suite's time together: what one of CI's two Linux
 * runners runs (`campfire.uiTests.part`), while the other runs every test but these. Balanced by the time between the
 * tests' "STARTED" lines in tests.yml's log. A class that is not here runs with the rest, so nothing is missed when one is added.
 */
val slowestUiTests = listOf(
    "RandomWalkTest",
    "LargeTextTourTest",
    "PressWhileTypingTest",
    "screens.importReport.ImportReviewTest",
    "screens.songDetails.PedalCoverageTest",
    "screens.songDetails.SongDetailsCombinationsTest",
    "screens.songDetails.stepping.StepBackToSongTest",
).map { "com.pandulapeter.campfire.presentation.ui.$it" }

tasks.test {
    useJUnitPlatform()
    val part = project.property("campfire.uiTests.part").toString()
    // The same names are what one part runs and the other leaves out, so together they run every test once.
    when (part) {
        "all" -> Unit
        "slowest" -> filter { slowestUiTests.forEach(::includeTestsMatching) }
        "rest" -> filter { slowestUiTests.forEach(::excludeTestsMatching) }
        else -> error("campfire.uiTests.part is \"$part\", not all, slowest, or rest.")
    }
    // A renamed class would only move to the other part, unnoticed but for the time it takes there.
    slowestUiTests.forEach { name ->
        check(file("src/test/kotlin/${name.replace('.', '/')}.kt").isFile) { "slowestUiTests names $name, which is gone." }
    }
    // tests.yml walks far from a seed of its own on every push to main and in a release's run (CAMPFIRE_RANDOM_WALK=long);
    // a pull request, the pre-commit hook, and a run by hand walk the fixed seed's few seconds, which can never fail for a
    // path nobody changed. The long walk's seed is named in the log before the tests start.
    val isLongWalk = providers.environmentVariable("CAMPFIRE_RANDOM_WALK").orNull == "long"
    // With the long walk, on CI's Linux runners, either part takes 17 to 20 minutes, and up to 40 on a runner that is slow
    // that day (both together 37 and 70); both without it take up to 55 on a Mac runner. A screen that never stops
    // animating keeps the test clock from ever idling, and without a bound it holds CI's runner for hours rather than
    // failing with the reports uploaded, so the bound is one only a hang reaches.
    timeout = Duration.ofMinutes(if (part != "all") 60 else if (isLongWalk) 90 else 75)
    systemProperty("java.awt.headless", "true")
    systemProperty("campfire.screenshots.versionName", project.property("campfire.versionName").toString())
    val walkSeed = if (isLongWalk) Random.nextInt(1, Int.MAX_VALUE).toString() else project.property("campfire.randomWalk.seed").toString()
    val walkSteps = project.property(if (isLongWalk) "campfire.randomWalk.longSteps" else "campfire.randomWalk.steps").toString()
    systemProperty("campfire.randomWalk.seed", walkSeed)
    systemProperty("campfire.randomWalk.steps", walkSteps)
    systemProperty("campfire.soundSequences", project.property("campfire.soundSequences").toString())
    systemProperty("campfire.nameSequences", project.property("campfire.nameSequences").toString())
    systemProperty("campfire.typingSequences", project.property("campfire.typingSequences").toString())
    systemProperty("campfire.composingSequences", project.property("campfire.composingSequences").toString())
    systemProperty("campfire.visualEditSequences", project.property("campfire.visualEditSequences").toString())
    systemProperty("campfire.brokenSongSequences", project.property("campfire.brokenSongSequences").toString())
    systemProperty("campfire.wholeSongSweep", project.property("campfire.wholeSongSweep").toString())
    // Before the tests rather than in them: a walk stopped by the task's timeout still leaves its seed in the log.
    // Not by the part without the walk, whose seed is another one and would replay nothing.
    if (part != "rest") doFirst { logger.lifecycle("The random walk starts from seed $walkSeed and takes $walkSteps steps.") }
    // The walk's watchdog names a step that never becomes idle on standard error, which reaches the console at once, even
    // when the timeout ends the test JVM before any report is written. No other UI test writes there.
    // Each test is named as it starts (they run one after the other), so that the last one named is the one a timeout ended: a
    // test that hangs outside the walk leaves no report either. A failure is written out whole, since on CI the log is what is
    // read first, and one that comes once in many runs may not come again.
    testLogging {
        events(
            org.gradle.api.tasks.testing.logging.TestLogEvent.STARTED,
            org.gradle.api.tasks.testing.logging.TestLogEvent.FAILED,
            org.gradle.api.tasks.testing.logging.TestLogEvent.STANDARD_ERROR,
        )
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        minGranularity = 2
    }
    // The app keeps its data in %APPDATA% on Windows, outside the temporary home each start gets; empty, it falls back to the home.
    environment("APPDATA", "")
}

tasks.named<JavaExec>("run") {
    dependsOn(downloadFonts)
    // Every run renders afresh from the library, which Gradle cannot see change.
    outputs.upToDateWhen { false }
    // Each part of a parallel run starts with this JVM's options (ParallelRun.kt), so this bounds every one of them: a
    // render needs about 1.6 GB, and without a bound each JVM may take a quarter of the machine, more than a CI runner
    // has for two of them.
    maxHeapSize = "2g"
    systemProperty("java.awt.headless", "true")
    systemProperty("campfire.screenshots.library", file("library").absolutePath)
    systemProperty("campfire.screenshots.renders", file("renders").absolutePath)
    systemProperty("campfire.screenshots.promoSong", rootProject.file("tools/promo-video/soundtrack.cho").absolutePath)
    systemProperty("campfire.screenshots.promoLibrary", rootProject.file("tools/promo-video/library").absolutePath)
    systemProperty("campfire.screenshots.screenshotTexts", rootProject.file("documentation/store-listings/screenshot-texts").absolutePath)
    systemProperty("campfire.screenshots.readme", rootProject.file("documentation/screenshots").absolutePath)
    systemProperty("campfire.screenshots.fonts", fonts.get().asFile.absolutePath)
    systemProperty("campfire.screenshots.appIcon", rootProject.file("app/desktop/src/main/composeResources/drawable/app_icon.png").absolutePath)
    systemProperty("campfire.screenshots.versionName", project.property("campfire.versionName").toString())
    // The app keeps its data in %APPDATA% on Windows, outside the temporary home each start gets; empty, it falls back to the home.
    environment("APPDATA", "")
}

/**
 * The timings of a large library and of the app's transitions frame by frame (`Benchmark.kt`), printed rather than
 * written anywhere. Not a test: the numbers are the machine's, so nothing runs it but the owner.
 * `campfire.benchmark.jvmArgs` adds JVM options to a run (another garbage collector, a heap size), space-separated.
 */
val benchmarkJvmArgs = project.property("campfire.benchmark.jvmArgs").toString().split(" ").filter { it.isNotBlank() }
tasks.register<JavaExec>("benchmark") {
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass = "com.pandulapeter.campfire.screenshots.BenchmarkKt"
    // As the desktop app runs: without it the largest Composables are never compiled, which the timings would show.
    jvmArgs(listOf("-XX:-DontCompileHugeMethods") + benchmarkJvmArgs)
    systemProperty("java.awt.headless", "true")
    systemProperty("campfire.screenshots.library", file("library").absolutePath)
    systemProperty("campfire.screenshots.versionName", project.property("campfire.versionName").toString())
    // The app keeps its data in %APPDATA% on Windows, outside the temporary home each start gets; empty, it falls back to the home.
    environment("APPDATA", "")
}
