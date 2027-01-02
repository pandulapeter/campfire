/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
import com.pandulapeter.campfire.buildLogic.caching.PathSystemProperty
import com.pandulapeter.campfire.buildLogic.tasks.CompileMidiHelper
import org.jetbrains.kotlin.gradle.plugin.mpp.TestExecutable
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest
import org.jetbrains.kotlin.gradle.tasks.KotlinNativeLink

plugins {
    id("campfire-library")
    id("campfire-koin")
}

kotlin {
    android {
        // The device tests' own MIDI device is described to the system in an XML resource (androidDeviceTest/res).
        androidResources {
            enable = true
        }
    }
    iosSimulatorArm64().binaries.withType<TestExecutable>().configureEach {
        linkerOpts("-sectcreate", "__TEXT", "__info_plist", file("src/iosTest/Info.plist").absolutePath)
    }
    sourceSets {
        commonMain.dependencies {
            api(project(":libs:midi:api"))
            implementation(libs.kotlin.coroutines)
        }
        commonTest.dependencies {
            implementation(project(":libs:midi:testing"))
            implementation(libs.kotlin.coroutines.test)
        }
    }
}

tasks.withType<KotlinNativeLink>().configureEach {
    if (binary is TestExecutable) inputs.file("src/iosTest/Info.plist").withPathSensitivity(PathSensitivity.RELATIVE)
}

/** CoreMIDI needs the system's MIDI server, which only a booted simulator runs. It is left booted, as it may be in use. */
tasks.named<KotlinNativeSimulatorTest>("iosSimulatorArm64Test") {
    val simulator = device
    standalone = false
    doFirst {
        val boot = ProcessBuilder("xcrun", "simctl", "bootstatus", simulator.get(), "-b").redirectErrorStream(true).start()
        val output = boot.inputStream.bufferedReader().readText()
        check(boot.waitFor() == 0) { "The simulator ${simulator.get()} could not be booted: $output" }
    }
}

/** Any JDK's JNI headers are the same, so those of the one the module is compiled with do. */
val jniHeadersHome = extensions.getByType<JavaToolchainService>()
    .launcherFor { languageVersion = JavaLanguageVersion.of(libs.versions.jvmTarget.get().toInt()) }
    .map { it.metadata.installationPath.asFile.absolutePath }

/** The library `NativeMidi.kt` loads, compiled for the host. */
val compileMidiHelper = tasks.register<CompileMidiHelper>("compileMidiHelper") {
    sources = layout.projectDirectory.dir("src/desktopMain/native")
    javaHome = jniHeadersHome
    libraryName = "campfiremidi"
    outputDirectory = layout.buildDirectory.dir("midiHelper")
}

/** What the tests listen with on macOS and Linux, never shipped. */
val compileMidiReceiver = tasks.register<CompileMidiHelper>("compileMidiReceiver") {
    sources = layout.projectDirectory.dir("src/desktopTest/native")
    javaHome = jniHeadersHome
    libraryName = "campfiremidireceiver"
    outputDirectory = layout.buildDirectory.dir("midiReceiver")
}

/** [compileMidiHelper]'s library for :app:desktop, asked for by this name, and by no attribute any other project uses. */
configurations.create("midiHelperElements") {
    isCanBeResolved = false
    attributes { attribute(Usage.USAGE_ATTRIBUTE, objects.named("campfire-native-helper")) }
    outgoing.artifact(compileMidiHelper)
}

tasks.named<Test>("desktopTest") {
    dependsOn(compileMidiHelper, compileMidiReceiver)
    jvmArgumentProviders.add(PathSystemProperty("compose.application.resources.dir", compileMidiHelper.get().outputDirectory.get().asFile))
    jvmArgumentProviders.add(PathSystemProperty("campfire.midiReceiver", compileMidiReceiver.get().outputDirectory.get().asFile))
}

/**
 * A simulated device behind an output of the system, for the real app to send to: `--args="korg"`, `"stomp"`, or
 * `"synth"`, and after it the output's name, which on Windows is that of a loopMIDI cable (SimulateMidiDevice.kt).
 */
tasks.register<JavaExec>("simulateMidiDevice") {
    dependsOn(compileMidiReceiver)
    mainClass = "com.pandulapeter.campfire.midi.implementation.SimulateMidiDeviceKt"
    classpath(tasks.named<Test>("desktopTest").map { it.classpath })
    systemProperty("campfire.midiReceiver", compileMidiReceiver.get().outputDirectory.get().asFile.absolutePath)
}
