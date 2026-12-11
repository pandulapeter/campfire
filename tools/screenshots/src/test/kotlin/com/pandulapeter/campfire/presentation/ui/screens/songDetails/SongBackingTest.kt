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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_groove_automatic
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.metronome_stop
import com.pandulapeter.campfire.presentation.resources.song_details_backing_groove
import com.pandulapeter.campfire.presentation.resources.song_details_backing_heard_part
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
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
 * A song's backing on its screen: a grid's play button starts the engine on the song's bars and lights the bar heard;
 * the dock's click offers play under it, its clicks being silent, and is its Stop while it sounds, naming the part heard
 * to a screen reader, or with the metronome off its own play and stop; no groove is picked there (the editor's Visual
 * pane's, `EditorGrooveSheetsTest`); the Backing tracks switch takes it away; and read only mode keeps the play button.
 */
@OptIn(ExperimentalTestApi::class)
internal class SongBackingTest {

    @Test
    fun `a grid’s play button plays the song’s bars and lights the bar heard`() = runAppTest(libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray())) {
        openSong()
        // The song's grooves are picked on the editor's Visual pane alone: here a section only plays.
        assertTrue(onAllNodes(grooveChip()).fetchSemanticsNodes().isEmpty(), "Song details offered to pick a groove.")
        tap(playButton())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        assertEquals(2, (metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment!!.bars, "The engine was not handed the grid’s bars.")
        // The section's chip and the dock's click button, which stops the backing while it sounds.
        val stop = hasContentDescription(string(Res.string.song_details_backing_stop)) and hasClickAction()
        assertEquals(2, onAllNodes(stop).fetchSemanticsNodes().size, "Playing did not turn the chip and the dock's button to Stop.")
        onNode(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction()).assertDoesNotExist()
        onNode(hasContentDescription(string(Res.string.metronome_stop)) and hasClickAction()).assertDoesNotExist()
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitForIdle()
        val firstBarLit = screen()
        metronome.beat(beatIndex = 0, accompanimentBar = 1)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { screen() != firstBarLit }
        // The dock's, drawn after the page.
        onAllNodes(stop).onLast().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        onNode(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction()).assertExists("The dock's button did not go back to the click.")
    }

    @Test
    fun `the dock’s Stop tells a screen reader the part heard, announced once as it starts`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openSong()
        tap(playButton())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        val heard = text(Res.string.song_details_backing_heard_part, "Chorus")
        // The dock's, drawn after the page.
        val stop = hasContentDescription(string(Res.string.song_details_backing_stop)) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stop).onLast().fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription) == heard }
        assertEquals(
            LiveRegionMode.Polite,
            onAllNodes(stop).onLast().fetchSemanticsNode().config.getOrNull(SemanticsProperties.LiveRegion),
            "The part heard is not announced as the backing starts.",
        )
        onAllNodes(stop).onLast().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
    }

    @Test
    fun `with the metronome off the dock holds the backing’s play and stop from the start`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        extraPreferences = mapOf("isMetronomeEnabled" to JsonPrimitive(false)),
    ) {
        openSong()
        // The section's chip and the dock's, there before anything plays rather than popping in as it starts.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().size == 2 }
        onAllNodes(playButton()).onLast().performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        val stop = hasContentDescription(string(Res.string.song_details_backing_stop)) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stop).fetchSemanticsNodes().size == 2 }
        onAllNodes(stop).onLast().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().size == 2 }
    }

    @Test
    fun `with backing tracks switched off a grid offers no backing`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        extraPreferences = mapOf("areBackingTracksEnabled" to JsonPrimitive(false)),
    ) {
        openSong()
        assertTrue(onAllNodes(playButton()).fetchSemanticsNodes().isEmpty(), "A grid offered its backing with backing tracks off.")
    }

    @Test
    fun `read only mode keeps the play button`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        extraPreferences = mapOf("isPerformanceModeEnabled" to JsonPrimitive(true)),
    ) {
        openSong()
        onNode(playButton()).assertExists("Read only mode took the play button away.")
    }

    private fun AppTestScope.openSong() {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().isNotEmpty() || backingOff() }
    }

    /** Whether the song's screen is up with no backing offered, which a test with backing tracks off waits for. */
    private fun AppTestScope.backingOff() = onAllNodes(hasText("Down by the", substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun AppTestScope.playButton() = hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction()

    private fun AppTestScope.grooveChip() =
        hasContentDescription(text(Res.string.song_details_backing_groove, string(Res.string.backing_groove_automatic))) and hasClickAction()

    private fun AppTestScope.screen() = onRoot().captureToImage().toPixelMap().let { pixels ->
        IntArray(pixels.width * pixels.height) { pixels.buffer[it] }.toList()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire song backing test"
        const val SONG_PATH = "songs/campfire_tests-song_backing.cho"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {key: G}

            {start_of_verse}
            [G]Down by the [C]water
            {end_of_verse}

            {start_of_grid: label="Chorus"}
            | D . . . | G . . . |
            {end_of_grid}
        """.trimIndent() + "\n"
    }
}
