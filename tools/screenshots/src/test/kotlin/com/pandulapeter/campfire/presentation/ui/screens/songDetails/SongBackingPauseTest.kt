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

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_backing_pause
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play_from_start
import com.pandulapeter.campfire.presentation.resources.song_details_backing_resume
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * A song's backing paused on its screen keeps the page as it was: what it played dimmed and the bar it comes back in at
 * lit, the page where the backing left it; its stop button, there while it plays and while it is paused, clears both
 * and takes the page back to the song's start.
 */
@OptIn(ExperimentalTestApi::class)
internal class SongBackingPauseTest {

    @Test
    fun `a pause keeps the played part dimmed and the bar it resumes from lit until the stop button clears both`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openSong()
        waitForIdle()
        assertTrue(onAllNodes(stopButton()).fetchSemanticsNodes().isEmpty(), "The stop button was there before anything played.")
        val unplayedIntro = pixelsUnder(INTRO)
        val unplayedChorus = pixelsUnder(CHORUS)
        onNode(fromStartButton()).performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stopButton()).fetchSemanticsNodes().isNotEmpty() }
        metronome.beat(beatIndex = 0, accompanimentBar = INTRO_BARS)
        mainClock.advanceTimeBy(1_000)
        val playedIntro = pixelsUnder(INTRO)
        assertNotEquals(unplayedIntro, playedIntro, "The intro was not dimmed once played.")
        onNode(pauseButton()).performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        mainClock.advanceTimeBy(1_000)
        assertEquals(playedIntro, pixelsUnder(INTRO), "The pause did not keep the intro dimmed.")
        assertNotEquals(unplayedChorus, pixelsUnder(CHORUS), "The pause did not keep the bar it resumes from lit.")
        onNode(stopButton()).assertExists("The stop button left as the backing was paused.")
        // Resumed, it comes in at the bar held lit.
        onNode(resumeButton()).performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        assertEquals(INTRO_BARS, (metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment?.startBar, "The backing did not resume where it was paused.")
        metronome.beat(beatIndex = 0, accompanimentBar = INTRO_BARS)
        onNode(pauseButton()).performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        onNode(stopButton()).performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { pixelsUnder(INTRO) == unplayedIntro && pixelsUnder(CHORUS) == unplayedChorus }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stopButton()).fetchSemanticsNodes().isEmpty() }
        onNode(fromStartButton()).assertExists("After a stop the backing's button did not play from the start.")
    }

    @Test
    fun `a pause keeps the page where the backing left it and the stop button takes it back to the song’s start`() = runAppTest(
        libraryFiles = mapOf(LONG_SONG_PATH to LONG_SONG.encodeToByteArray()),
    ) {
        tap(hasText(LONG_TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(fromStartButton()).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        val intro = hasText(INTRO)
        val chorus = hasText(CHORUS)
        assertTrue(isShown(intro) && !isShown(chorus), "The song did not open at its start with its chorus out of view.")
        onNode(fromStartButton()).performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        metronome.beat(beatIndex = 0, accompanimentBar = INTRO_BARS)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(chorus) }
        onNode(pauseButton()).performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        mainClock.advanceTimeBy(1_000)
        assertTrue(isShown(chorus) && !isShown(intro), "The pause moved the page.")
        onNode(stopButton()).performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(intro) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stopButton()).fetchSemanticsNodes().isEmpty() }
    }

    private fun AppTestScope.openSong() {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(fromStartButton()).fetchSemanticsNodes().isNotEmpty() }
    }

    /** The pixels of the grid under the heading [label], across the window, without the heading and its chip. */
    private fun AppTestScope.pixelsUnder(label: String): List<Int> {
        val heading = onNode(hasText(label)).fetchSemanticsNode().boundsInRoot
        val pixels = captureWindow().toPixelMap()
        val rows = heading.bottom.toInt() until minOf(pixels.height, (heading.bottom + GRID_HEIGHT).toInt())
        return rows.flatMap { y -> (0 until pixels.width).map { x -> pixels[x, y].hashCode() } }
    }

    /** Whether the node [matcher] finds is whole within the window, where the reader sees it. */
    private fun AppTestScope.isShown(matcher: SemanticsMatcher): Boolean {
        val window = onAllNodes(isRoot()).onFirst().fetchSemanticsNode().boundsInRoot
        val bounds = onAllNodes(matcher).fetchSemanticsNodes().firstOrNull()?.boundsInRoot ?: return false
        // A node scrolled out of the window is clipped to nothing.
        return !bounds.isEmpty && bounds.top >= window.top && bounds.bottom <= window.bottom
    }

    private fun AppTestScope.fromStartButton() = hasContentDescription(string(Res.string.song_details_backing_play_from_start)) and hasClickAction()

    private fun AppTestScope.pauseButton() = hasContentDescription(string(Res.string.song_details_backing_pause)) and hasClickAction()

    private fun AppTestScope.resumeButton() = hasContentDescription(string(Res.string.song_details_backing_resume)) and hasClickAction()

    /** A Stop: while the backing is paused only the one beside its button, no chip showing stop then. */
    private fun AppTestScope.stopButton() = hasContentDescription(string(Res.string.song_details_backing_stop)) and hasClickAction()

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val INTRO = "Intro"
        const val CHORUS = "Chorus"
        const val INTRO_BARS = 2
        const val GRID_HEIGHT = 48
        const val TITLE = "Campfire backing pause test"
        const val SONG_PATH = "songs/campfire_tests-backing_pause.cho"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {key: G}

            {start_of_grid: label="$INTRO"}
            | G . . . | C . . . |
            {end_of_grid}

            {start_of_grid: label="$CHORUS"}
            | D . . . | G . . . |
            {end_of_grid}
        """.trimIndent() + "\n"
        const val LONG_TITLE = "Campfire long backing pause test"
        const val LONG_SONG_PATH = "songs/campfire_tests-long_backing_pause.cho"
        val LONG_SONG = """
            {title: $LONG_TITLE}
            {artist: Campfire Tests}
            {key: G}

            {start_of_grid: label="$INTRO"}
            | G . . . | C . . . |
            {end_of_grid}

        """.trimIndent() + "\n" + (1..6).joinToString("\n") { verse ->
            "{start_of_verse: label=\"Verse $verse\"}\n" + (1..8).joinToString("\n") { "Words of the verse $verse, line $it, with no chords" } + "\n{end_of_verse}\n"
        } + """

            {start_of_grid: label="$CHORUS"}
            | D . . . | G . . . |
            {end_of_grid}
        """.trimIndent() + "\n"
    }
}
