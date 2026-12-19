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

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_backing_pause
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * An ABC tune in a song's backing: the grid's play chip plays the song, and the tune after the grid is heard at its place,
 * its chords on the band and its notes on a melody of their own, its pickup and short last bar as written; the tune's own
 * heading plays the song from it, the note heard is lit in its staff, and the page follows the staff system heard.
 */
@OptIn(ExperimentalTestApi::class)
internal class SongTuneBackingTest {

    @Test
    fun `a tune after a grid is heard in the song’s backing with its melody`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(playButton()).onFirst().performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        // The tune is heard as its drawing is, a moment after the page opens: a backing already playing takes it in then.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.accompaniment()?.bars == GRID_BARS + TUNE_BARS }
        val accompaniment = metronome.accompaniment()!!
        val melody = accompaniment.tracks.flatMap { it.hits }.filter { it.hit.voice == InstrumentVoice.VIBRAPHONE }
        assertEquals(listOf(62, 67, 71, 67, 67, 64, 62), melody.map { it.hit.notes.single() })
        assertEquals(setOf(GRID_BARS), accompaniment.pickupBars)
        assertEquals(mapOf(GRID_BARS to 1, GRID_BARS + TUNE_BARS - 1 to 2), accompaniment.shortBars)
        onAllNodes(stopButton()).onLast().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
    }

    @Test
    fun `a tune’s heading plays the song from the tune`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        // The tune's chip shows once the backing has heard it, beside the grid's.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().size == 2 }
        onAllNodes(playButton()).onLast().performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.accompaniment() != null }
        assertEquals(GRID_BARS, metronome.accompaniment()!!.startBar)
        onAllNodes(stopButton()).onLast().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
    }

    @Test
    fun `a tune the backing cannot play keeps no play button waiting for it`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.replace("M:3/4\n", "M:none\n").encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription("Amazing Grace", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        // The grid's alone: the one that waited for the tune to be heard leaves once it is, playing nothing.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.song_details_backing_play))).fetchSemanticsNodes().size == 1 }
        onNode(playButton()).assertExists()
    }

    @Test
    fun `a verse sung over a tune plays the tune again under its lyrics`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SUNG_SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        // The tune's chip and the verse's, once the backing has heard the tune.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().size == 2 }
        onAllNodes(playButton()).onFirst().performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.accompaniment() != null }
        val accompaniment = metronome.accompaniment()!!
        assertEquals(2 * TUNE_BARS, accompaniment.bars)
        val melody = accompaniment.tracks.flatMap { it.hits }.filter { it.hit.voice == InstrumentVoice.VIBRAPHONE }
        assertEquals(2 * 7, melody.size)
        onAllNodes(stopButton()).onFirst().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
    }

    @Test
    fun `the note heard is lit in the engraved tune`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().size == 2 }
        val tune = hasContentDescription("Amazing Grace", substring = true)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(tune).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(playButton()).onLast().performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.accompaniment() != null }
        // The pickup's first beat plays no note of it, so nothing is lit; the next bar opens on its G.
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS)
        mainClock.advanceTimeBy(500)
        val unlit = pixelsOf(tune)
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS + 1)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { pixelsOf(tune) != unlit }
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { pixelsOf(tune) == unlit }
    }

    @Test
    fun `a tune’s line is dimmed from its clef once its first bar is played`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().size == 2 }
        val tune = hasContentDescription("Amazing Grace", substring = true)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(tune).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(playButton()).onLast().performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.accompaniment() != null }
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS)
        mainClock.advanceTimeBy(500)
        val written = clefInkOf(tune)
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS + 2)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { clefInkOf(tune) > written + DIMMED_BY }
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { clefInkOf(tune) < written + DIMMED_BY / 2 }
    }

    @Test
    fun `a pause keeps a tune’s played bars dimmed until the stop button clears them`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().size == 2 }
        val tune = hasContentDescription("Amazing Grace", substring = true)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(tune).fetchSemanticsNodes().isNotEmpty() }
        val written = clefInkOf(tune)
        onAllNodes(playButton()).onLast().performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.accompaniment() != null }
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS + 2)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { clefInkOf(tune) > written + DIMMED_BY }
        onNode(hasContentDescription(string(Res.string.song_details_backing_pause)) and hasClickAction()).performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        mainClock.advanceTimeBy(1_000)
        assertTrue(clefInkOf(tune) > written + DIMMED_BY, "The pause did not keep the tune's played bars dimmed.")
        // Paused, no chip shows stop: the one left is the backing's own stop button.
        onNode(stopButton()).performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { clefInkOf(tune) < written + DIMMED_BY / 2 }
    }

    @Test
    fun `the page follows the staff system of the bar heard in a tune taller than the screen`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to LONG_SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        val title = hasContentDescription(LONG_TUNE, substring = true)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().isNotEmpty() && onAllNodes(title).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(playButton()).onFirst().performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.accompaniment() != null }
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitForIdle()
        assertTrue(isShown(title), "The tune's first system was not in view as its first bar played.")
        metronome.beat(beatIndex = 0, accompanimentBar = LONG_TUNE_BARS - 1)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { !isShown(title) }
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(title) }
        onAllNodes(stopButton()).onFirst().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
    }

    @Test
    fun `a block of two ABC tunes has a play chip and lights the second tune’s notes as it plays`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to TWO_TUNES_SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        val second = hasContentDescription(SECOND_TUNE, substring = true)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().isNotEmpty() && onAllNodes(second).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(playButton()).onFirst().performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.accompaniment() != null }
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        mainClock.advanceTimeBy(500)
        val unlit = pixelsOf(second)
        metronome.beat(beatIndex = 0, accompanimentBar = 1)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { pixelsOf(second) != unlit }
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { pixelsOf(second) == unlit }
        onAllNodes(stopButton()).onFirst().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
    }

    /** Whether the node [matcher] finds is whole within the window, where the reader sees it. */
    private fun AppTestScope.isShown(matcher: SemanticsMatcher): Boolean {
        val window = onAllNodes(isRoot()).onFirst().fetchSemanticsNode().boundsInRoot
        val bounds = onAllNodes(matcher).fetchSemanticsNodes().firstOrNull()?.boundsInRoot ?: return false
        // A node scrolled out of the window is clipped to nothing.
        return !bounds.isEmpty && bounds.top >= window.top && bounds.bottom <= window.bottom
    }

    /** The pixels of the staff under the tune's title, whose node is the title's slot alone. */
    private fun AppTestScope.pixelsOf(title: SemanticsMatcher): List<Int> {
        val bounds = onNode(title).fetchSemanticsNode().boundsInRoot
        val window = captureWindow().toPixelMap()
        val top = bounds.bottom.toInt()
        return (top until minOf(top + STAFF_HEIGHT, window.height)).flatMap { y -> (bounds.left.toInt() until bounds.right.toInt()).map { x -> window[x, y].hashCode() } }
    }

    /**
     * How light the darkest pixel is where the staff under the tune's title starts, in the first columns anything is drawn
     * in, where its clef stands: the clef's ink, lighter once it is dimmed.
     */
    private fun AppTestScope.clefInkOf(title: SemanticsMatcher): Float {
        val window = captureWindow().toPixelMap()
        val top = onNode(title).fetchSemanticsNode().boundsInRoot.bottom.toInt()
        val rows = top until minOf(top + STAFF_HEIGHT, window.height)
        val background = window[0, top]
        val start = (0 until window.width).first { x -> rows.any { y -> window[x, y] != background } }
        return rows.minOf { y -> (start until start + LINE_START_WIDTH).minOf { x -> window[x, y].luminance() } }
    }

    private fun SilentMetronome.accompaniment(): Accompaniment? = (playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment

    private fun AppTestScope.stopButton() = hasContentDescription(string(Res.string.song_details_backing_stop)) and hasClickAction()

    private fun AppTestScope.playButton() = hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction()

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire tune test"
        const val SONG_PATH = "songs/campfire_tests-tune.cho"
        const val GRID_BARS = 2
        const val STAFF_HEIGHT = 80
        const val LINE_START_WIDTH = 40
        const val DIMMED_BY = 0.1f
        const val TUNE_BARS = 4

        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {time: 4/4}

            {start_of_grid: label="Intro"}
            | G . . . | C . . . |
            {end_of_grid}

            {start_of_abc}
            X:1
            T:Amazing Grace
            M:3/4
            L:1/4
            K:G
            D|"G"G2 B/G/|"C"G2 E|"G"D2|]
            {end_of_abc}
        """.trimIndent() + "\n"

        const val SECOND_TUNE = "Second Lantern"

        val TWO_TUNES_SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_abc}
            X:1
            T:First Lantern
            M:4/4
            L:1/4
            K:G
            "G"G A B c|]

            X:2
            T:$SECOND_TUNE
            M:4/4
            L:1/4
            K:D
            "D"D E F G|]
            {end_of_abc}
        """.trimIndent() + "\n"

        const val LONG_TUNE = "Long Lantern Reel"
        const val LONG_TUNE_BARS = 24

        val LONG_SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_abc}
            X:1
            T:$LONG_TUNE
            M:4/4
            L:1/4
            K:G
        """.trimIndent() + "\n" + List(LONG_TUNE_BARS) { "\"G\"GABc|" }.joinToString("\n") + "\n{end_of_abc}\n"

        val SUNG_SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_abc}
            X:1
            T:Amazing Grace
            M:3/4
            L:1/4
            K:G
            D|"G"G2 B/G/|"C"G2 E|"G"D2|]
            {end_of_abc}

            {start_of_verse}
            {x_campfire_over: Amazing Grace}
            A[G]mazing grace, how [C]sweet the [G]sound
            {end_of_verse}
        """.trimIndent() + "\n"
    }
}
