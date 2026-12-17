/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import com.pandulapeter.campfire.screenshots.AppTestScope
import java.io.File
import java.io.IOException

/** The name of the Backing screen's draft in the data directory's `preferences` folder, for `runAppTest`'s `preferenceFiles`. */
internal const val BACKING_DRAFT_FILE = "backing-draft.cho"

/** The Backing screen's draft as it is stored, or null before anything was written. */
internal fun AppTestScope.storedBackingDraft(): String? {
    val file = File(dataDirectory, "preferences/$BACKING_DRAFT_FILE")
    // Windows refuses to read a file while it is being replaced, so such a look is taken again.
    repeat(READ_ATTEMPTS - 1) {
        try {
            return file.takeIf { it.exists() }?.readText()
        } catch (exception: IOException) {
            Thread.sleep(10)
        }
    }
    return file.takeIf { it.exists() }?.readText()
}

private const val READ_ATTEMPTS = 100
