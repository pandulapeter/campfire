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

import java.nio.file.Path

/** Encrypts the file as Windows does a Store package's folder, by its own tool. False where there is no such encryption. */
internal fun Path.encryptOnWindows(): Boolean {
    if (!isWindows) return false
    ProcessBuilder("cipher", "/e", "/a", toString()).redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectErrorStream(true).start().waitFor()
    return isEncryptedByWindows.also { if (!it) println("Windows could not encrypt a file here.") }
}
