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

import org.gradle.api.Project
import org.gradle.api.services.BuildService
import org.gradle.api.services.BuildServiceParameters

/** The device the libraries' device tests run on, which takes one module's tests at a time. */
internal abstract class AndroidTestDevice : BuildService<BuildServiceParameters.None>

/**
 * Runs this module's device tests only while no other module's run on the device. Gradle would start every module's at
 * once on the one emulator, whose memory then runs out (the system kills test processes mid-run), and whose processor
 * shared that way slows the tests that compare their own timings.
 */
internal fun Project.runDeviceTestsOneModuleAtATime() {
    val device = gradle.sharedServices.registerIfAbsent("androidTestDevice", AndroidTestDevice::class.java) {
        maxParallelUsages.set(1)
    }
    tasks.named { it == "connectedAndroidDeviceTest" }.configureEach {
        usesService(device)
    }
}

/**
 * Whether this build runs the libraries' device tests. Every test is named as a backtick sentence, DEX allows a space in
 * a name only from version 040 (Android 11), and AGP dexes a library's test APK for the library's own minSdk, with no
 * setting of its own: such a build raises the libraries' minSdk to Android 11's. An app built in the same invocation
 * fails its manifest merge rather than shipping with it; a build that runs no device test keeps the real minSdk.
 */
internal fun Project.runsDeviceTests() = gradle.startParameter.taskNames.any { taskName ->
    taskName.substringAfterLast(":").let { it.contains("DeviceTest") || it.contains("connectedCheck", ignoreCase = true) }
}
