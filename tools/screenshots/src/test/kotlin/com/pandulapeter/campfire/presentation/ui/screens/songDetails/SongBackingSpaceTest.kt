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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_auto_scroll_pause
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.song_details_backing_pause
import com.pandulapeter.campfire.presentation.resources.song_details_backing_resume
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Space on a song with a backing: in pages it plays the backing from the loop's first bar, pauses it, and resumes it from
 * the bar it was paused in; in one column, where the song can scroll by itself, it scrolls the song instead.
 */
@OptIn(ExperimentalTestApi::class)
internal class SongBackingSpaceTest {

    @Test
    fun `Space plays a paged song’s backing from its first bar, pauses it, and resumes it where it was paused`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openSong()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        pressSpace()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        val accompaniment = (metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment!!
        assertEquals(0, accompaniment.startBar, "Space did not start the backing at the loop's first bar.")
        metronome.beat(beatIndex = 0, accompanimentBar = 2)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(pauseButton()).fetchSemanticsNodes().isNotEmpty() }
        pressSpace()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(resumeButton()).fetchSemanticsNodes().isNotEmpty() }
        pressSpace()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        val resumed = (metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment!!
        assertEquals(2, resumed.startBar, "Space did not resume the backing at the bar it was paused in.")
        metronome.beat(beatIndex = 0, accompanimentBar = 2)
        pressSpace()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
    }

    @Test
    fun `in one column Space still scrolls the song by itself`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        songLayout = SongLayout.CONTINUOUS,
    ) {
        openSong()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        // The song scrolling by itself draws a frame after frame, so the clock is moved by hand while it does.
        mainClock.autoAdvance = false
        try {
            pressSpace()
            repeat(FRAMES) { mainClock.advanceTimeByFrame() }
            assertTrue(onAllNodes(hasContentDescription(string(Res.string.song_details_auto_scroll_pause))).fetchSemanticsNodes().isNotEmpty(), "Space did not start scrolling.")
            assertTrue(metronome.playback.value !is MetronomePlayback.Playing, "Space started the backing instead of scrolling.")
        } finally {
            pressSpace()
            mainClock.advanceTimeByFrame()
            mainClock.autoAdvance = true
        }
    }

    private fun AppTestScope.openSong() {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.song_details_backing_play))).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.pressSpace() = onRoot().performKeyInput { pressKey(Key.Spacebar) }

    private fun AppTestScope.pauseButton() = hasContentDescription(string(Res.string.song_details_backing_pause)) and hasClickAction()

    private fun AppTestScope.resumeButton() = hasContentDescription(string(Res.string.song_details_backing_resume)) and hasClickAction()

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val FRAMES = 10
        const val TITLE = "Campfire Space backing test"
        const val SONG_PATH = "songs/campfire_tests-space_backing.cho"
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
