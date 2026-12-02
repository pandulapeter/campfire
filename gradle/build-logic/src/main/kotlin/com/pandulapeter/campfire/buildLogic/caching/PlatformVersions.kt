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

import org.gradle.api.provider.ValueSource
import org.gradle.api.provider.ValueSourceParameters
import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject

/**
 * The operating system the tests run on: its name, version, and architecture, and on a GitHub runner the image it was
 * made from (`ImageOS`, `ImageVersion`), whose update brings new system libraries, fonts, and tools under an unchanged
 * module. Each of these is asked only when a task's inputs are, so a build that runs no such task never asks.
 */
internal abstract class OperatingSystemVersion : ValueSource<String, ValueSourceParameters.None> {

    override fun obtain() = listOf(
        System.getProperty("os.name"),
        System.getProperty("os.version"),
        System.getProperty("os.arch"),
        System.getenv("ImageOS").orEmpty(),
        System.getenv("ImageVersion").orEmpty(),
    ).joinToString(" ")
}

/**
 * The Chrome the browser tests run in, found as karma-chrome-launcher finds it: `CHROME_BIN`, else the browser's usual
 * place on the system. A new Chrome changes the regular expressions, the text formatting, and the file system the web's
 * tests meet.
 */
internal abstract class ChromeVersion @Inject constructor(
    private val execOperations: ExecOperations,
) : ValueSource<String, ValueSourceParameters.None> {

    override fun obtain(): String {
        val chrome = System.getenv("CHROME_BIN")?.takeIf { it.isNotBlank() }
            ?: CANDIDATES.firstOrNull { File(it).canExecute() }
            ?: return UNKNOWN_PLATFORM
        return execOperations.output(chrome, "--version")
    }

    private companion object {
        val CANDIDATES = listOf(
            "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
            "/usr/bin/google-chrome",
            "/usr/bin/google-chrome-stable",
            "/usr/bin/chromium-browser",
            "/usr/bin/chromium",
            "C:/Program Files/Google/Chrome/Application/chrome.exe",
        )
    }
}

/**
 * The Xcode the developer folder (`DEVELOPER_DIR`, else `xcode-select`'s) names: its linker and SDKs make every iOS
 * binary, and its frameworks are under every Foundation call the iOS tests make.
 */
internal abstract class XcodeVersion @Inject constructor(
    private val execOperations: ExecOperations,
) : ValueSource<String, ValueSourceParameters.None> {

    override fun obtain() = execOperations.output("xcodebuild", "-version")
}

/** The simulator runtimes installed, one of which the iOS tests boot. */
internal abstract class SimulatorRuntimes @Inject constructor(
    private val execOperations: ExecOperations,
) : ValueSource<String, ValueSourceParameters.None> {

    override fun obtain() = execOperations.output("xcrun", "simctl", "list", "runtimes")
}

/** What [command] prints, or [UNKNOWN_PLATFORM] where it cannot be run. */
private fun ExecOperations.output(vararg command: String): String {
    val output = ByteArrayOutputStream()
    val result = runCatching {
        exec {
            commandLine(*command)
            standardOutput = output
            errorOutput = ByteArrayOutputStream()
            isIgnoreExitValue = true
        }
    }.getOrNull()
    return if (result?.exitValue == 0) output.toString(Charsets.UTF_8).trim() else UNKNOWN_PLATFORM
}

/** A platform whose version cannot be asked: the tests on it still run, but their results are never taken from the cache. */
internal const val UNKNOWN_PLATFORM = "unknown"
