/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.buildLogic.extensions

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Project
import org.gradle.api.plugins.BasePluginExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType

/**
 * Configures the shared set of targets every Campfire library module compiles for: Android, desktop (JVM), iOS and web (wasmJs).
 * The Android namespace is derived from the Gradle path, so modules only need to override it when they want something else.
 */
@OptIn(ExperimentalWasmDsl::class, ExperimentalKotlinGradlePluginApi::class)
internal fun Project.configureKotlinMultiplatform(
    extension: KotlinMultiplatformExtension,
) {
    // A klib carries the name of the artifact it is built into, which is the name of the Gradle project by default -
    // and several modules here are called "api" or "implementation". Derived from the whole path instead, so that no
    // two of them claim the same identity and the klib loader has nothing to disambiguate.
    extensions.configure<BasePluginExtension> {
        archivesName.set(path.removePrefix(":").replace(":", "-"))
    }
    // A coroutine test's outer entry point often hides the failing assertion's line in Gradle's short output.
    tasks.withType<Test>().configureEach {
        testLogging.exceptionFormat = TestExceptionFormat.FULL
    }
    runDeviceTestsOneModuleAtATime()
    linkFewWasmProgramsAtATime()
    val testBuildType = when (val value = property("campfire.iosTestBuildType")) {
        "debug" -> NativeBuildType.DEBUG
        "release" -> NativeBuildType.RELEASE
        else -> error("campfire.iosTestBuildType is \"$value\", not debug or release.")
    }
    skipIosTestsOfOtherShards()
    extension.apply {
        jvmToolchain {
            languageVersion.set(JavaLanguageVersion.of(libs.version("jvmTarget").toInt()))
        }
        extension.configure<KotlinMultiplatformAndroidLibraryTarget> {
            namespace = "com.pandulapeter.campfire" + path.replace(":", ".").replace("-", "_")
            minSdk = libs.version(if (runsDeviceTests()) "android-deviceTestMinSdk" else "android-minSdk").toInt()
            compileSdk {
                version = release(libs.version("android-compileSdk").toInt()) {
                    minorApiLevel = libs.version("android-compileSdkMinor").toInt()
                }
            }
            packaging {
                resources {
                    excludes += "/META-INF/{AL2.0,LGPL2.1}"
                }
            }
            // Every module's common tests run on a device too (connectedAndroidDeviceTest, CI's Android test job), where
            // ART, Android's ICU regular expressions and Normalizer, and its file system are underneath them. No host
            // test: it would run them once more on the desktop JVM, over android.jar's stubs, which desktopTest covers.
            withDeviceTestBuilder {
                sourceSetTreeName = "test"
            }.configure {
                instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            }
        }
        jvm("desktop") {
            // Lambdas as classes of the jar rather than made by the JVM on their first use: the desktop app loads the song
            // view's ahead of the first song opened (SongViewClasses.kt), which takes about a thousand of them.
            compilerOptions {
                freeCompilerArgs.addAll("-Xlambdas=class", "-Xsam-conversions=class")
            }
        }
        iosArm64()
        // The common tests run on the simulator from a debug test binary, Kotlin's default, unless campfire.iosTestBuildType
        // asks for one built as the app's release framework is, with Kotlin/Native's optimizations on: the code that ships,
        // but a link several times longer per module, which only CI's runs from scratch (a release's) pay.
        // The tests that guard against quadratic work compare times within one run, so they hold on either.
        iosSimulatorArm64 {
            if (testBuildType != NativeBuildType.DEBUG) {
                binaries.test(listOf(testBuildType))
                testRuns.named("test") {
                    setExecutionSourceFrom(binaries.getTest(testBuildType))
                }
            }
        }
        wasmJs {
            browser {
                // Every module's common tests run in headless Chrome too (CI's web test job), where the browser's own
                // regular expressions, number formatting, and text handling are underneath them. One Karma configuration
                // serves them all: some suites take far longer there than mocha's two seconds a test.
                testTask {
                    useKarma {
                        useChromeHeadless()
                        useConfigDirectory(rootDir.resolve("gradle/karma.config.d"))
                    }
                }
            }
        }
        // The default template has no group for the two JVM targets, so code both of them need (java.io.File) would
        // otherwise be kept twice. Extended rather than replaced: a dependsOn written by hand switches the default
        // template off for the whole module. The Android target is matched by its type, the AGP KMP library target,
        // since it is not one of the targets the template's own withAndroidTarget() knows.
        applyDefaultHierarchyTemplate {
            common {
                group("jvmShared") {
                    withJvm()
                    withCompilations { it.target is KotlinMultiplatformAndroidLibraryTarget }
                }
            }
        }
        sourceSets.commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.findLibrary("kotlin-coroutines-test").get())
        }
        sourceSets.named("androidDeviceTest").dependencies {
            implementation(libs.findLibrary("androidx-test-runner").get())
        }
        // kotlinx-coroutines-test still marks its virtual time (runCurrent, advanceTimeBy, advanceUntilIdle) experimental,
        // and every coroutine test drives it. Every test source set opts in, not just commonTest, since a compilation
        // takes its opt-ins from the source set it is built from; the library comes with the opt-in, so that the marker
        // resolves in a module whose tests start no coroutine.
        sourceSets.matching { it.name.endsWith("Test") }.configureEach {
            languageSettings.optIn("kotlinx.coroutines.ExperimentalCoroutinesApi")
        }
    }
}

/**
 * Leaves this module's iOS tests to another runner when `campfire.iosTestShard` (`<shard>/<shards>`, `1/1` runs them all)
 * hands them to one: CI splits them over several, since a module's test link cannot come from the build cache and, one
 * after another on one three-core runner, they took the better part of an hour. The modules with tests are dealt out in
 * the order of their paths, which spreads the heavy ones (the formats, the import, sync, the storage) over the shards and
 * needs no list to keep: a module that gains tests takes its turn. The test's compilation, link, and run are skipped,
 * not left out of the command line, so that the unqualified task still names every module; skipped by `onlyIf`, since
 * the Kotlin plugin sets these tasks' `enabled` itself, by whether the host can run them.
 */
private fun Project.skipIosTestsOfOtherShards() {
    val value = property("campfire.iosTestShard").toString()
    val (shard, shards) = value.split("/").mapNotNull(String::toIntOrNull).takeIf { it.size == 2 && it[0] in 1..it[1] }
        ?: error("campfire.iosTestShard is \"$value\", not <shard>/<shards>.")
    if (shards == 1) return
    val modulesWithTests = rootProject.allprojects
        .filter { module -> module.file("src/commonTest").isDirectory || module.file("src/iosTest").isDirectory }
        .map { it.path }
        .sorted()
    val index = modulesWithTests.indexOf(path)
    if (index < 0 || index % shards == shard - 1) return
    tasks.matching { task ->
        task.name == "iosSimulatorArm64Test" ||
            task.name == "compileTestKotlinIosSimulatorArm64" ||
            (task.name.startsWith("link") && task.name.endsWith("TestIosSimulatorArm64"))
    }.configureEach {
        onlyIf("campfire.iosTestShard hands this module's iOS tests to another runner") { false }
    }
}
