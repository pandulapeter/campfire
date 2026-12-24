/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.update

import com.pandulapeter.campfire.presentation.ui.platform.AppBuild
import com.pandulapeter.campfire.presentation.ui.platform.appBuild
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.TimeUnit

/** On Linux nothing: its packages name no oldest system to compare with. */
internal actual suspend fun runningOperatingSystemVersion(): String? = when (appBuild) {
    AppBuild.MACOS -> System.getProperty("os.version")
    AppBuild.WINDOWS -> withContext(Dispatchers.IO) { readWindowsBuild() }?.let { "10.0.$it" }
    else -> null
}

/**
 * The build number, which alone tells one Windows 10 or 11 from another: Java's own `os.version` is 10.0 on all of them,
 * and it has no registry API.
 */
private fun readWindowsBuild(): String? = try {
    val process = ProcessBuilder("reg", "query", "HKLM\\SOFTWARE\\Microsoft\\Windows NT\\CurrentVersion", "/v", "CurrentBuildNumber")
        .redirectErrorStream(true)
        .start()
    if (process.waitFor(COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
        windowsBuildOf(process.inputStream.bufferedReader().readText())
    } else {
        process.destroy()
        null
    }
} catch (exception: IOException) {
    println("Update check: the Windows build could not be read: ${exception::class.simpleName}")
    null
}

/** The build number in what `reg query` prints of the value, or null where it printed none. */
internal fun windowsBuildOf(output: String) = WINDOWS_BUILD.find(output)?.groupValues?.get(1)

private val WINDOWS_BUILD = Regex("CurrentBuildNumber\\s+REG_SZ\\s+(\\d+)")

private const val COMMAND_TIMEOUT_SECONDS = 10L
