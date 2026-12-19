/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_hidden_unsung
import com.pandulapeter.campfire.presentation.resources.backing_played_under
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A hidden grid on the editor's Visual pane, heard only under the parts played over it: its play chip plays the song from
 * the first bar it is heard under one, and one nothing is played over has no chip, having nothing to play; while a part
 * played over it is heard, it shows that part being played through its bars, its chip showing stop; its head names the
 * parts played over it, in words.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualHiddenGridTest {

    @Test
    fun `a hidden grid’s play chip plays it under the first part played over it and one heard nowhere has none`() = runHiddenGridTest {
        val play = hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction()
        // The Verse grid's and the two verses', not the Bridge's.
        assertEquals(3, onAllNodes(play).fetchSemanticsNodes().size)
        onAllNodes(play)[0].performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
    }

    @Test
    fun `a hidden grid names the parts played over it and one heard nowhere says so`() = runHiddenGridTest {
        val playedUnder = text(Res.string.backing_played_under, "").trim()
        onNode(hasText(playedUnder, substring = true) and hasText("Verse 1", substring = true) and hasText("Verse 2", substring = true))
            .assertExists("The grid did not name its parts.")
        onNode(hasText(string(Res.string.backing_hidden_unsung))).assertExists("The grid heard nowhere did not say so.")
    }

    @Test
    fun `a hidden grid shows stop while a part played over it is heard`() = runHiddenGridTest {
        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        // The first verse's first bar, the grid's first: the verse and the grid it is played over both show stop.
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        val stop = hasContentDescription(string(Res.string.song_details_backing_stop)) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stop).fetchSemanticsNodes().size == 2 }
    }

    private fun runHiddenGridTest(block: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        block()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire visual hidden grid test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_hidden_grid.cho"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_grid: label="Groundwork"}
            {x_campfire_hidden}
            | G . . . | C . . . |
            {end_of_grid}

            {start_of_grid: label="Bridge"}
            {x_campfire_hidden}
            | Em . . . | D . . . |
            {end_of_grid}

            {start_of_verse: Verse 1}
            {x_campfire_over: Groundwork}
            [G]Paper boats on the [C]river
            {end_of_verse}

            {start_of_verse: Verse 2}
            {x_campfire_over: Groundwork}
            [G]Lanterns on the [C]water
            {end_of_verse}

        """.trimIndent()
    }
}
