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

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_chart_from_song
import com.pandulapeter.campfire.presentation.resources.backing_chart_song_other_meter
import com.pandulapeter.campfire.presentation.resources.backing_chart_songs_none_for_meter
import com.pandulapeter.campfire.presentation.resources.songs_no_search_results_hint
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tapScrolledTo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** From a song…: a chart of another meter is listed, disabled and naming its meter, under a line saying what would take it. */
@OptIn(ExperimentalTestApi::class)
internal class BackingChartSongPickerTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a chart in another meter is listed disabled with its meter and a press takes nothing`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openBacking()
        val draftBefore = storedBackingDraft()
        tapScrolledTo(hasText(string(Res.string.backing_chart_from_song)) and hasClickAction())
        val row = hasText(TITLE) and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(row).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasText(string(Res.string.backing_chart_songs_none_for_meter, TimeSignature.COMMON_TIME.toString())) and inSheet)
            .assertExists("The line does not say to change the time signature.")
        val meter = string(Res.string.backing_chart_song_other_meter, "6/8")
        val texts = onNode(row, useUnmergedTree = false).fetchSemanticsNode().config.getOrElse(SemanticsProperties.Text) { emptyList() }
        assertTrue(onAllNodes(hasText(meter, substring = true) and inSheet).fetchSemanticsNodes().isNotEmpty(), "The row does not name its meter: $texts")
        val item = onNode(hasText(TITLE) and inSheet and hasClickAction(), useUnmergedTree = false)
        item.assertIsNotEnabled()
        item.performClick()
        waitForIdle()
        assertTrue(onAllNodes(row).fetchSemanticsNodes().isNotEmpty(), "A press on a song of another meter closed the sheet.")
        assertEquals(draftBefore, storedBackingDraft(), "A song of another meter was taken.")

        onNode(hasSetTextAction() and inSheet).performTextInput("zzz")
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(row).fetchSemanticsNodes().isEmpty() }
        onNode(hasText(string(Res.string.songs_no_search_results_hint)) and inSheet).assertExists("A search finding nothing says nothing.")
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire jig test"
        const val SONG_PATH = "songs/campfire_tests-chart_jig.cho"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {time: 6/8}

            {start_of_grid: Jig}
            | G . . . . . | D . . . . . |
            {end_of_grid}
        """.trimIndent() + "\n"
    }
}
