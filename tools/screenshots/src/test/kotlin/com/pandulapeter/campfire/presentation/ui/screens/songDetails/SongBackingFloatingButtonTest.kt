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
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.song_details_backing_pause
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play_from_start
import com.pandulapeter.campfire.presentation.resources.song_details_backing_resume
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.presentation.resources.song_details_next_page
import com.pandulapeter.campfire.presentation.resources.song_details_next_section
import com.pandulapeter.campfire.presentation.resources.song_details_scroll_down
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonPrimitive
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The backing's play and pause, which resumes where it was paused, is the last of the step buttons whatever the dock holds, under the next one, the click's
 * button staying the click's; its first press is remembered on the device, which ends its halo; a song with no backing
 * has none.
 */
@OptIn(ExperimentalTestApi::class)
internal class SongBackingFloatingButtonTest {

    @Test
    fun `the backing’s button floats under the next button and plays, pauses, and resumes the backing`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        extraPreferences = mapOf(
            "isDockMetronomeEnabled" to JsonPrimitive(false),
            "isDockTunerEnabled" to JsonPrimitive(false),
            "areChordDiagramsEnabled" to JsonPrimitive(false),
            "areScaleSuggestionsEnabled" to JsonPrimitive(false),
        ),
    ) {
        playPauseAndResumeFromFloatingButton()
    }

    @Test
    fun `beside the tempo chip the backing’s button stands there too and its first press is remembered`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        assertEquals(false, storedPreferences()["isSongBackingPlayed"]?.jsonPrimitive?.boolean ?: false)
        playPauseAndResumeFromFloatingButton()
        onNode(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction()).assertExists("The click's button was lost.")
        waitForLibrary { storedPreferences()["isSongBackingPlayed"]?.jsonPrimitive?.boolean == true }
    }

    @Test
    fun `a back gesture dragged shows the backing stopped and stops it only once let go of`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().isNotEmpty() }
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        onNode(playButton()).performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(pauseButton()).fetchSemanticsNodes().isNotEmpty() }

        startBackGesture()
        dragBackGesture(0.5f)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(metronome.playback.value is MetronomePlayback.Playing, "The backing stopped while the gesture was still dragged.")
        cancelBackGesture()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(pauseButton()).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(metronome.playback.value is MetronomePlayback.Playing, "A gesture called off stopped the backing.")

        swipeBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Stopped }
        // Stopped rather than paused, on the song it was played on.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `a short song’s stop is right above its play and gives way as a larger text brings the next button`() =
        stopBesidePlay(pageTurn = PageTurn.PAGE, isRow = false)

    @Test
    fun `in a row a short song’s stop is right beside its play and slides aside as a larger text brings the next button`() =
        stopBesidePlay(pageTurn = PageTurn.COLUMN, isRow = true)

    @Test
    fun `a song with no backing has no backing button`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to "{title: $TITLE}\n\n{start_of_verse}\nWords with no chords\n{end_of_verse}\n".encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText("Words with no chords", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        onNode(playButton()).assertDoesNotExist()
    }

    private fun stopBesidePlay(pageTurn: PageTurn, isRow: Boolean) = runAppTest(
        window = TestWindow.DESKTOP,
        pageTurn = pageTurn,
        libraryFiles = mapOf(SONG_PATH to SHORT_SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        onNode(nextButton()).assertDoesNotExist()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        onNode(playButton()).performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        onNode(pauseButton()).performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(resumeButton()).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        val play = onNode(resumeButton()).fetchSemanticsNode().boundsInRoot
        val besidePlay = onNode(stopButton()).fetchSemanticsNode().boundsInRoot
        assertEquals(isRow, besidePlay.right <= play.left, "The buttons are not laid out as the test means them to be.")
        val gap = if (isRow) play.left - besidePlay.right else play.top - besidePlay.bottom
        assertTrue(gap in 0f..play.width / 2, "The stop is not right beside the play: $besidePlay, $play.")

        val fontScale = viewModel.fontScaleController.fontScale
        viewModel.fontScaleController.setFontScale(LARGE_FONT_SCALE)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(nextButton()).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        val next = onNode(nextButton()).fetchSemanticsNode().boundsInRoot
        val beyondNext = onNode(stopButton()).fetchSemanticsNode().boundsInRoot
        assertTrue(if (isRow) beyondNext.right <= next.left else beyondNext.bottom <= next.top, "The stop did not make room for the next button: $beyondNext, $next.")
        assertEquals(play, onNode(resumeButton()).fetchSemanticsNode().boundsInRoot, "The play moved.")

        viewModel.fontScaleController.setFontScale(fontScale)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(nextButton()).fetchSemanticsNodes().isEmpty() }
        waitForIdle()
        assertEquals(besidePlay, onNode(stopButton()).fetchSemanticsNode().boundsInRoot, "The stop did not come back beside the play.")
    }

    private fun AppTestScope.playPauseAndResumeFromFloatingButton() {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        val play = onNode(playButton()).fetchSemanticsNode().boundsInRoot
        val next = onAllNodes(nextButton()).fetchSemanticsNodes().single().boundsInRoot
        assertEquals(next.right, play.right, 1f, "The backing's button is not in the step buttons' column.")
        assertTrue(play.top >= next.bottom, "The backing's button is not under the next button.")
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        onNode(playButton()).performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        metronome.beat(beatIndex = 0, accompanimentBar = 2)
        onNode(pauseButton()).performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        // Resumed, it plays again from the start of the bar it was paused in.
        onNode(resumeButton()).performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        assertEquals(2, (metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment?.startBar, "The backing did not resume where it was paused.")
        metronome.beat(beatIndex = 0, accompanimentBar = 2)
        onNode(pauseButton()).performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
    }

    private fun AppTestScope.playButton() = hasContentDescription(string(Res.string.song_details_backing_play_from_start)) and hasClickAction()

    private fun AppTestScope.pauseButton() = hasContentDescription(string(Res.string.song_details_backing_pause)) and hasClickAction()

    private fun AppTestScope.resumeButton() = hasContentDescription(string(Res.string.song_details_backing_resume)) and hasClickAction()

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
        const val LARGE_FONT_SCALE = 2f

        private val VERSES = (1..12).joinToString("\n\n") { verse ->
            """
            {start_of_verse}
            {x_campfire_over: $INTRO}
            [G]Lanterns along the [C]harbour wall $verse
            [D]glowing until the [G]morning call $verse
            {end_of_verse}
            """.trimIndent()
        }
        private val HEAD = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {key: G}

            {start_of_grid: label="$INTRO"}
            | G . . . | C . . . | D . . . | G . . . |
            {end_of_grid}

        """.trimIndent() + "\n"
        val SONG = HEAD + VERSES + "\n"
        val SHORT_SONG = HEAD + VERSES.split("\n\n").take(2).joinToString("\n\n") + "\n"
    }
}
