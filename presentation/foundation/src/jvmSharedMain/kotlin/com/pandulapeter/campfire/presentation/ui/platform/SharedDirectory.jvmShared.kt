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

/**
 * The `shared` directory of [cacheDirectory], where Android puts every file it hands another app (an attachment opened,
 * a share), created if missing. Its first use in a process empties what earlier processes left, which nothing else does
 * (the system clears an app's cache only once the device runs low on storage). It is never emptied later in the same
 * process: an app a copy went to may still read it, or reopen it through its address, while Campfire runs.
 */
internal fun sharedDirectoryIn(cacheDirectory: File): File {
    val directory = File(cacheDirectory, SHARED_DIRECTORY)
    synchronized(emptiedDirectories) {
        if (emptiedDirectories.add(directory.absolutePath)) {
            directory.listFiles()?.forEach { it.deleteRecursively() }
        }
    }
    return directory.apply { mkdirs() }
}

private val emptiedDirectories = mutableSetOf<String>()

private const val SHARED_DIRECTORY = "shared"
