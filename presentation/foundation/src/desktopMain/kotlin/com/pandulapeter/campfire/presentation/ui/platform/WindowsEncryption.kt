/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/** Whether Windows keeps the file encrypted, as it can a Store package's own folder, so that only who may decrypt it can open it. */
internal val Path.isEncryptedByWindows
    get() = isWindows && (Files.getAttribute(this, "dos:attributes") as Int) and FILE_ATTRIBUTE_ENCRYPTED != 0

/**
 * Takes Windows' encryption off this file, a copy made for another app to open where it lies, in the app's own folder: an
 * app that may not decrypt it would be refused. By Windows' own tool, since the JVM has no call for it. A file it cannot
 * be taken off is left as it is, for the other app to try.
 */
internal fun File.removeWindowsEncryption() {
    try {
        if (!toPath().isEncryptedByWindows) return
        val exitCode = ProcessBuilder("cipher", "/d", "/a", absolutePath)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
            .waitFor()
        println(if (toPath().isEncryptedByWindows) "Could not decrypt a file for another app (exit code $exitCode)." else "Decrypted a file for another app.")
    } catch (exception: Exception) {
        println("Could not decrypt a file for another app: ${exception.message}")
    }
}

private const val FILE_ATTRIBUTE_ENCRYPTED = 0x4000
