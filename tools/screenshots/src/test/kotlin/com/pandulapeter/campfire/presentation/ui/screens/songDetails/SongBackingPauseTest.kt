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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performClick
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.MetronomeStopReason
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.metronome_stopped_interrupted
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.song_details_backing_pause
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play_from_start
import com.pandulapeter.campfire.presentation.resources.song_details_backing_resume
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * A song's backing paused on its screen keeps the page as it was: what it played dimmed and the bar it comes back in at
 * lit, the page where the backing left it; its stop button, there while it plays and while it is paused, clears both
 * and takes the page back to the song's start. A call, another app's audio, or the output going away pauses it the same
 * way, walked through the demo House of the Rising Sun; the song editor's Visual pane, which holds no pause, is left with
 * none.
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

    @Test
    fun `a backing started by mistake and stopped in its first bars takes the page back to where it was`() = runAppTest(
        libraryFiles = mapOf(LONG_SONG_PATH to LONG_SONG.encodeToByteArray()),
    ) {
        tap(hasText(LONG_TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(fromStartButton()).fetchSemanticsNodes().isNotEmpty() }
        val intro = hasText(INTRO)
        val chorus = hasText(CHORUS)
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        val stops = listOf<AppTestScope.() -> Unit>({ onAllNodes(stopButton()).onFirst().performSemanticsAction(SemanticsActions.OnClick) }, { pressBack() })
        stops.forEach { stop ->
            onNode(chorus).performScrollTo()
            waitForIdle()
            assertTrue(isShown(chorus) && !isShown(intro), "The song was not scrolled to its end.")
            onNode(fromStartButton()).performClick()
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
            metronome.beat(beatIndex = 0, accompanimentBar = 0)
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(intro) }
            waitForIdle()
            stop()
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(chorus) && !isShown(intro) }
        }
    }

    @Test
    fun `a call pauses House of the Rising Sun where it was and it plays again only when asked`() = runAppTest {
        tap(hasText(RISING_SUN_TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(fromStartButton()).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        val unplayedLine = firstLinePixels()
        onNode(fromStartButton()).performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }

        // In the count-in: paused at the bar it was started at, nothing starting again by itself.
        metronome.lose(MetronomeStopReason.AUDIO_INTERRUPTED)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(resumeButton()).fetchSemanticsNodes().isNotEmpty() }
        val starts = metronome.starts
        mainClock.advanceTimeBy(5_000)
        assertEquals(starts, metronome.starts, "The backing started again by itself after the call.")
        assertEquals(0, resume(metronome), "A call in the count-in did not pause at the song's start.")

        // In the first verse's last lines: paused at the bar heard, its first line, played, still dimmed.
        metronome.beat(beatIndex = 0, accompanimentBar = LATER_BAR)
        mainClock.advanceTimeBy(1_000)
        val playedLine = firstLinePixels()
        assertNotEquals(unplayedLine, playedLine, "The first verse was not dimmed once played.")
        metronome.lose(MetronomeStopReason.AUDIO_INTERRUPTED)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(resumeButton()).fetchSemanticsNodes().isNotEmpty() }
        mainClock.advanceTimeBy(1_000)
        assertEquals(playedLine, firstLinePixels(), "The call did not keep the first verse dimmed.")
        assertEquals(starts + 1, metronome.starts, "The backing started again by itself after the call.")
        assertEquals(LATER_BAR, resume(metronome), "The backing did not resume at the bar heard when the call came.")

        // A later verse pressed and not reached yet, then the headphones pulled: paused at that verse.
        metronome.beat(beatIndex = 0, accompanimentBar = LATER_BAR)
        chipBeside(RISING_SUN_LATER_VERSE).performSemanticsAction(SemanticsActions.OnClick)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { playingStartBar(metronome).let { it != null && it != LATER_BAR } }
        val laterVerseBar = checkNotNull(playingStartBar(metronome))
        metronome.lose(MetronomeStopReason.OUTPUT_DISCONNECTED)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(resumeButton()).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(laterVerseBar, resume(metronome), "The headphones pulled did not pause at the verse pressed.")

        // Resumed while the call is still on, the start refused: still paused at the same bar.
        metronome.lose(MetronomeStopReason.AUDIO_REFUSED)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(resumeButton()).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(laterVerseBar, resume(metronome), "A resume refused lost the place it was resuming.")
        onAllNodes(stopButton()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
    }

    @Test
    fun `an interruption on the song editor’s Visual pane leaves no pause`() = runAppTest {
        tap(hasText(RISING_SUN_TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(fromStartButton()).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        val unplayedLine = firstLinePixels()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        val visualTab = (hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction()
        tap(visualTab)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playChip()).fetchSemanticsNodes().isNotEmpty() }
        val chip = onAllNodes(playChip()).onFirst()
        chip.performScrollTo()
        chip.performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { playingStartBar(metronome) != null }
        metronome.beat(beatIndex = 0, accompanimentBar = LATER_BAR)
        metronome.lose(MetronomeStopReason.AUDIO_INTERRUPTED)
        waitForIdle()
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(visualTab).fetchSemanticsNodes().isEmpty() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(fromStartButton()).fetchSemanticsNodes().isNotEmpty() }
        // The snackbar naming the call would lie over the line.
        waitUntil(timeoutMillis = SNACKBAR_TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.metronome_stopped_interrupted))).fetchSemanticsNodes().isEmpty() }
        assertTrue(onAllNodes(resumeButton()).fetchSemanticsNodes().isEmpty(), "Song details offered to resume what the editor played.")
        assertEquals(unplayedLine, firstLinePixels(), "Song details dimmed what the editor played.")
        onNode(fromStartButton()).performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        assertEquals(0, playingStartBar(metronome), "Song details did not play from the start.")
        onAllNodes(stopButton()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
    }

    /** Presses the backing button's Resume and answers the loop's bar the engine was started at. */
    private fun AppTestScope.resume(metronome: SilentMetronome): Int? {
        val starts = metronome.starts
        // Pressed by its action: the page scrolled by the test may lay something over the button's middle.
        onNode(resumeButton()).performSemanticsAction(SemanticsActions.OnClick)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.starts > starts && metronome.playback.value is MetronomePlayback.Playing }
        return playingStartBar(metronome)
    }

    /** The pixels of House of the Rising Sun's first sung line, which its first verse's first bars light and then dim. */
    private fun AppTestScope.firstLinePixels(): List<Int> {
        val line = onAllNodes(hasContentDescription(RISING_SUN_FIRST_LINE, substring = true)).onFirst()
        line.performScrollTo()
        val pixels = line.captureToImage().toPixelMap()
        return List(pixels.width * pixels.height) { pixels.buffer[it] }
    }

    private fun playingStartBar(metronome: SilentMetronome) = (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment?.startBar

    /** The play chip level with the heading [label]. */
    private fun AppTestScope.chipBeside(label: String): SemanticsNodeInteraction {
        onNode(hasText(label)).performScrollTo()
        val heading = onNode(hasText(label)).fetchSemanticsNode().boundsInRoot
        val chips = onAllNodes(playChip())
        val index = chips.fetchSemanticsNodes().indices.minBy { abs(chips[it].fetchSemanticsNode().boundsInRoot.center.y - heading.center.y) }
        return chips[index]
    }

    private fun AppTestScope.playChip() = hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction()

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
        const val SNACKBAR_TIMEOUT_MILLIS = 30_000L
        const val INTRO = "Intro"
        const val CHORUS = "Chorus"
        const val INTRO_BARS = 2
        const val RISING_SUN_LATER_VERSE = "Verse 4"

        /** A bar of House of the Rising Sun's first verse past its first line, after its picking pattern and its intro. */
        const val LATER_BAR = 22
        const val RISING_SUN_FIRST_LINE = "There"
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
