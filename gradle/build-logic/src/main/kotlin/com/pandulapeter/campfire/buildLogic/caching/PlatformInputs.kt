/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.buildLogic.caching

import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.targets.js.testing.KotlinJsTest
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest
import org.jetbrains.kotlin.gradle.tasks.KotlinNativeLink

/**
 * Lets a test task's or an iOS link's result come from the build cache only where it cannot differ from a run: every
 * input that decides it is declared, the platform under it included, which Gradle and Kotlin do not count by
 * themselves. A new JDK, operating system or runner image, Chrome, Xcode, or simulator runtime runs the tests again (and
 * a new Xcode links again) over code that did not change.
 *
 * The JVM's `Test` is cacheable by Gradle's own choice; Kotlin's browser and simulator test tasks are not by default,
 * since what they run outside the build is theirs to declare, and are made so here with what they run: the whole folder
 * of the test bundle or binary (Compose resources beside the code included), the Karma configuration, and the npm lock
 * file the browser tests' runner is installed by. A platform that cannot be asked keeps that task out of the cache.
 */
internal fun Project.declarePlatformInputs() {
    val system = providers.of(OperatingSystemVersion::class.java) {}
    tasks.withType<Test>().configureEach {
        inputs.property("operatingSystem", system)
        inputs.property("javaRuntime", javaLauncher.map { "${it.metadata.vendor} ${it.metadata.javaRuntimeVersion}" })
    }
    val chrome = providers.of(ChromeVersion::class.java) {}
    val karmaConfiguration = rootProject.layout.projectDirectory.dir("gradle/karma.config.d")
    val npmLock = rootProject.layout.projectDirectory.dir("kotlin-js-store")
    tasks.withType<KotlinJsTest>().configureEach {
        cacheOn(chrome)
        inputs.property("operatingSystem", system)
        inputs.property("chrome", chrome)
        inputs.dir(inputFileProperty.map { it.asFile.parentFile }).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("testBundle")
        inputs.dir(karmaConfiguration).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("karmaConfiguration")
        inputs.dir(npmLock).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("npmLock")
    }
    val xcode = providers.of(XcodeVersion::class.java) {}
    val simulatorRuntimes = providers.of(SimulatorRuntimes::class.java) {}
    tasks.withType<KotlinNativeSimulatorTest>().configureEach {
        cacheOn(xcode)
        cacheOn(simulatorRuntimes)
        inputs.property("operatingSystem", system)
        inputs.property("xcode", xcode)
        inputs.property("simulatorRuntimes", simulatorRuntimes)
        inputs.dir(executableProperty.map { it.singleFile.parentFile }).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("testBinary")
    }
    tasks.withType<KotlinNativeLink>().configureEach {
        inputs.property("xcode", xcode)
    }
}

private fun Task.cacheOn(platform: Provider<String>) {
    outputs.cacheIf("every input of the test run is declared, its platform's version among them") { platform.get() != UNKNOWN_PLATFORM }
}
