/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_new_groove
import com.pandulapeter.campfire.presentation.resources.backing_start_over
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.tap

/**
 * From a section's open grooves sheet, a new groove started from the preset [preset] (New groove, then the start-from
 * picker), and its groove sheet closed once it is up, which writes it into the song as the section's.
 */
@OptIn(ExperimentalTestApi::class)
internal fun AppTestScope.startGrooveFrom(preset: String) {
    tap(hasText(string(Res.string.backing_new_groove)) and hasClickAction() and hasAnyAncestor(isDialog()))
    val row = hasText(preset) and hasClickAction() and hasAnyAncestor(isDialog())
    waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(row).fetchSemanticsNodes().isNotEmpty() }
    onNode(row).performScrollTo()
    tap(row)
    // The groove sheet is up once its Start over button is, and alone once the picker has slid away.
    val close = hasContentDescription(string(Res.string.close)) and hasClickAction() and hasAnyAncestor(isDialog())
    waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        onAllNodes(hasContentDescription(string(Res.string.backing_start_over)) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty() &&
            onAllNodes(close).fetchSemanticsNodes().size == 1
    }
    tap(close)
}

private const val TIMEOUT_MILLIS = 10_000L
