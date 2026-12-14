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
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.presentation.resources.song_details_next_page
import com.pandulapeter.campfire.presentation.resources.song_details_next_section
import com.pandulapeter.campfire.presentation.resources.song_details_scroll_down
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * With every other Dock switch off the backing's play and stop would be all the dock holds, so there is no dock: the
 * button floats just above the next step button, in the same column, and plays and stops the backing as the dock's did.
 */
@OptIn(ExperimentalTestApi::class)
internal class SongBackingFloatingButtonTest {

    @Test
    fun `the backing’s button floats above the next button and plays the backing`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        extraPreferences = mapOf(
            "isDockMetronomeEnabled" to JsonPrimitive(false),
            "isDockTunerEnabled" to JsonPrimitive(false),
            "areChordDiagramsEnabled" to JsonPrimitive(false),
            "areScaleSuggestionsEnabled" to JsonPrimitive(false),
        ),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        // The section chips play the backing too, under the same name; the floating button is the one at the end edge.
        val plays = onAllNodes(playButton()).fetchSemanticsNodes()
        val playIndex = plays.indices.maxBy { plays[it].boundsInRoot.right }
        val play = plays[playIndex].boundsInRoot
        val next = onAllNodes(nextButton()).fetchSemanticsNodes().single().boundsInRoot
        assertEquals(next.right, play.right, 1f, "The backing's button is not in the step buttons' column.")
        assertTrue(play.bottom <= next.top, "The backing's button is not above the next button.")
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        onAllNodes(playButton())[playIndex].performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stopButton()).fetchSemanticsNodes().isNotEmpty() }
        val stops = onAllNodes(stopButton()).fetchSemanticsNodes()
        onAllNodes(stopButton())[stops.indices.maxBy { stops[it].boundsInRoot.right }].performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
    }

    private fun AppTestScope.playButton() = hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction()

    private fun AppTestScope.stopButton() = hasContentDescription(string(Res.string.song_details_backing_stop)) and hasClickAction()

    private fun AppTestScope.nextButton(): SemanticsMatcher = listOf(
        Res.string.song_details_next_section,
        Res.string.song_details_next_page,
        Res.string.song_details_scroll_down,
    ).map { hasContentDescription(string(it)) }.reduce(SemanticsMatcher::or) and hasClickAction()

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire floating backing test"
        const val SONG_PATH = "songs/campfire_tests-floating_backing.cho"
        const val INTRO = "Spark intro"

        private val VERSES = (1..12).joinToString("\n\n") { verse ->
            """
            {start_of_verse}
            {x_campfire_over: $INTRO}
            [G]Lanterns along the [C]harbour wall $verse
            [D]glowing until the [G]morning call $verse
            {end_of_verse}
            """.trimIndent()
        }
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {key: G}

            {start_of_grid: label="$INTRO"}
            | G . . . | C . . . | D . . . | G . . . |
            {end_of_grid}

        """.trimIndent() + "\n" + VERSES + "\n"
    }
}
