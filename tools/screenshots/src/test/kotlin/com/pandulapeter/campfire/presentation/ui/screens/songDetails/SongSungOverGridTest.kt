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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Verses sung over an intro's grid: each verse's heading has a play chip that starts the song's backing at that verse's
 * first bar, the page follows the lyric line heard (in pages and in one column), and a hidden grid is not drawn.
 */
@OptIn(ExperimentalTestApi::class)
internal class SongSungOverGridTest {

    @Test
    fun `a sung verse plays from its chip and the pages follow its lines`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openSong()
        assertTrue(onAllNodes(hasText(HIDDEN, substring = true)).fetchSemanticsNodes().isEmpty(), "The hidden grid was drawn.")
        val metronome = playLastVerse()
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(INTRO) && !isShown(lineOf(VERSES, 1)) }
        metronome.beat(beatIndex = 0, accompanimentBar = LAST_VERSE_FIRST_BAR)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(lineOf(VERSES, 1)) && !isShown(INTRO) }
    }

    @Test
    fun `in one column the line sung is scrolled to`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        songLayout = SongLayout.CONTINUOUS,
    ) {
        openSong()
        val metronome = playLastVerse()
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(INTRO) && !isShown(lineOf(VERSES, 2)) }
        // The verse's third bar is its second line's first chord.
        metronome.beat(beatIndex = 2, accompanimentBar = LAST_VERSE_FIRST_BAR + 2)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(lineOf(VERSES, 2)) }
    }

    private fun AppTestScope.openSong() {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().size == VERSES + 1 }
    }

    /** Scrolls to the last verse's play chip and presses it, answering the engine once it plays. */
    private fun AppTestScope.playLastVerse(): SilentMetronome {
        val verse = onAllNodes(playButton()).onLast()
        verse.performScrollTo()
        waitForIdle()
        verse.performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        val accompaniment = (metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment!!
        assertEquals(LAST_VERSE_FIRST_BAR, accompaniment.startBar, "The verse's play chip did not start the backing at the verse.")
        assertEquals(LAST_VERSE_FIRST_BAR + GRID_BARS, accompaniment.bars, "The whole song was not the loop, or the hidden grid played.")
        return metronome
    }

    /** Whether the node [text] names (its text or its description, a chorded line's) is within the window. */
    private fun AppTestScope.isShown(text: String): Boolean {
        val window = onAllNodes(isRoot()).onFirst().fetchSemanticsNode().boundsInRoot
        val bounds = (onAllNodes(hasText(text)).fetchSemanticsNodes() + onAllNodes(hasContentDescription(text, substring = true)).fetchSemanticsNodes())
            .firstOrNull()?.boundsInRoot ?: return false
        // A node scrolled out of the window is clipped to nothing.
        return !bounds.isEmpty && bounds.top >= window.top && bounds.bottom <= window.bottom
    }

    private fun AppTestScope.playButton() = hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction()

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire sung over a grid test"
        const val SONG_PATH = "songs/campfire_tests-sung_over_grid.cho"
        const val INTRO = "Ember intro"
        const val HIDDEN = "Unseen chart"
        const val VERSES = 12
        const val GRID_BARS = 4
        const val LAST_VERSE_FIRST_BAR = GRID_BARS * VERSES

        /** The words that end the line [line] (1 or 2) of the verse [verse], told apart from every other verse's. */
        fun lineOf(verse: Int, line: Int) = if (line == 1) "river number $verse" else "mill wheel $verse"

        private val VERSE_TEXT = (1..VERSES).joinToString("\n\n") { verse ->
            """
            {start_of_verse}
            {x_campfire_over: $INTRO}
            [G]Paper boats on the [C]${lineOf(verse, 1)}
            [D]drifting past the old [G]${lineOf(verse, 2)}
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

            {start_of_grid: label="$HIDDEN"}
            {x_campfire_hidden}
            | Em . . . | C . . . |
            {end_of_grid}

        """.trimIndent() + "\n" + VERSE_TEXT + "\n"
    }
}
