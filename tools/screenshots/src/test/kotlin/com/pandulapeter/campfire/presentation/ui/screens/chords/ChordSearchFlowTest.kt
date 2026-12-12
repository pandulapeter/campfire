/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.chords

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.chords_common
import com.pandulapeter.campfire.presentation.resources.chords_search_heading
import com.pandulapeter.campfire.presentation.resources.chords_search_no_chord
import com.pandulapeter.campfire.presentation.resources.library_key_down
import com.pandulapeter.campfire.screenshots.openChords
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test

/**
 * The Chords tab's key and search: the key stepped down from C to B, a whole chord the key does not list found apart from
 * the key's own, and a search that matches nothing told so.
 */
@OptIn(ExperimentalTestApi::class)
internal class ChordSearchFlowTest {

    @Test
    fun `a stepped key lists its chords, a chord outside it is found, and a search matching nothing says so`() = runAppTest {
        openChords()
        tap(hasContentDescription(string(Res.string.library_key_down)))
        waitUntil { onAllNodes(hasText(text(Res.string.chords_common, "B")), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }

        onNode(hasSetTextAction()).performTextReplacement("C7#9")
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText("C7♯9"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }

        onNode(hasSetTextAction()).performTextReplacement("m7")
        waitUntil { onAllNodes(hasText(text(Res.string.chords_search_heading, "m7", "B")), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }

        onNode(hasSetTextAction()).performTextReplacement("xyz")
        waitUntil { onAllNodes(hasText(text(Res.string.chords_search_no_chord, "xyz")), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    }
}

/** A chord the tables do not hold is searched for on its strings, off the main thread. */
private const val TIMEOUT_MILLIS = 10_000L
