/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.messages

import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.listSeparator

/**
 * The first [MAXIMUM_NAMED_FILES] of [fileNames] for the end of a sentence that counts them all, an ellipsis standing for
 * the rest: a full disk fails every file of a run, and one line is not the place for all their names.
 */
fun namedFiles(fileNames: List<String>): String =
    (fileNames.take(MAXIMUM_NAMED_FILES) + listOfNotNull("…".takeIf { fileNames.size > MAXIMUM_NAMED_FILES })).joinIsolated(listSeparator())

private const val MAXIMUM_NAMED_FILES = 3
