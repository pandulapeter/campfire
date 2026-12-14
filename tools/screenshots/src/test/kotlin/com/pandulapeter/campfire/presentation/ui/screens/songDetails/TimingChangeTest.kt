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

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_timing_pick
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.opensTempoSheet
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A later `{tempo}` and `{time}` are a line where they stand: a song that fits the screen with one is read whole, with
 * nothing to step, and the metronome button after each line, the opening's included, sets the dock's tempo to it.
 */
@OptIn(ExperimentalTestApi::class)
internal class TimingChangeTest {

    @Test
    fun `a short song that changes its time is read whole with its change in place`() = runAppTest(
        window = TestWindow(width = 800.dp, height = 600.dp),
        songs = listOf(SONG_FILE),
    ) {
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText(SONG_TITLE))
        tap(hasText(SONG_TITLE) and hasClickAction())
        // The line's description wraps the signature in a direction isolate, so it is found by the signature alone.
        val change = hasContentDescription("3/4", substring = true)
        waitUntil(timeoutMillis = OPEN_TIMEOUT_MILLIS) { onAllNodes(change, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        val chorus = hasText(CHORUS_LINE, substring = true) or hasContentDescription(CHORUS_LINE, substring = true)
        assertTrue(onAllNodes(chorus, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty(), "The chorus under the change is not on the screen.")
        val steps = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo), useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue(steps.isEmpty(), "A song that fits the screen with a change of time is stepped through.")
        // The opening's line and the change's, in the song's order, each with its button.
        val picks = onAllNodes(hasContentDescription(string(Res.string.song_details_timing_pick)) and hasClickAction())
        assertEquals(2, picks.fetchSemanticsNodes().size)
        picks[1].performClick()
        waitUntil(timeoutMillis = OPEN_TIMEOUT_MILLIS) { "140" in tempoChipText() }
        picks[0].performClick()
        waitUntil(timeoutMillis = OPEN_TIMEOUT_MILLIS) { "100" in tempoChipText() }
    }

    /** Everything the dock's tempo chip says. */
    private fun AppTestScope.tempoChipText() = onNode(opensTempoSheet()).fetchSemanticsNode().config.let { config ->
        config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text } +
            config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString()
    }
}

private const val SONG_TITLE = "A Change of Time"
private const val SONG_FILE = "campfire_tests-a_change_of_time.cho"
private const val CHORUS_LINE = "Waltzing back to"
private const val OPEN_TIMEOUT_MILLIS = 10_000L
