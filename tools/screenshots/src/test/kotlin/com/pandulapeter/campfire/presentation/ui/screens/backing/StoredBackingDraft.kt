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

/** The name of the Backing screen's draft in the data directory's `preferences` folder, for `runAppTest`'s `preferenceFiles`. */
internal const val BACKING_DRAFT_FILE = "backing-draft.cho"

/** The Backing screen's draft as it is stored, or null before anything was written. */
internal fun AppTestScope.storedBackingDraft() = File(dataDirectory, "preferences/$BACKING_DRAFT_FILE").takeIf { it.exists() }?.readText()
