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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_style_automatic
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.preferences_page_song
import com.pandulapeter.campfire.presentation.resources.settings_dock_metronome_description
import com.pandulapeter.campfire.presentation.resources.settings_preferences
import com.pandulapeter.campfire.presentation.resources.song_details_backing_style
import com.pandulapeter.campfire.presentation.resources.song_details_backing_heard_part
import com.pandulapeter.campfire.presentation.resources.song_details_backing_pause
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play_from_start
import com.pandulapeter.campfire.presentation.resources.song_details_backing_resume
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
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
 * the backing has a play and stop of its own beside the step buttons, never the click's, naming the part heard to a
 * screen reader, whatever the metronome; no style is picked there (the editor's Visual pane's, `EditorStyleSheetsTest`); the Backing tracks switch takes it away; and read only mode keeps the
 * play button.
 */
@OptIn(ExperimentalTestApi::class)
internal class SongBackingTest {

    @Test
    fun `a grid’s play button plays the song’s bars and lights the bar heard`() = runAppTest(libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray())) {
        openSong()
        // The song's styles are picked on the editor's Visual pane alone: here a section only plays.
        assertTrue(onAllNodes(styleChip()).fetchSemanticsNodes().isEmpty(), "Song details offered to pick a style.")
        tap(playButton())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        assertEquals(2, (metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment!!.bars, "The engine was not handed the grid’s bars.")
        // The section's chip and the stop beside the backing's own button stop, that button pauses; the tempo chip's stays
        // the click's.
        val stop = hasContentDescription(string(Res.string.song_details_backing_stop)) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stop).fetchSemanticsNodes().size == 2 && onAllNodes(pauseButton()).fetchSemanticsNodes().size == 1 }
        onNode(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction()).assertExists("The click's button became the backing's.")
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitForIdle()
        val firstBarLit = screen()
        metronome.beat(beatIndex = 0, accompanimentBar = 1)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { screen() != firstBarLit }
        onNode(pauseButton()).performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        onNode(resumeButton()).assertExists("The backing's button did not offer to resume.")
    }

    @Test
    fun `the backing’s Pause tells a screen reader the part heard, announced once as it starts`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openSong()
        tap(playButton())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        val heard = text(Res.string.song_details_backing_heard_part, "Chorus")
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(pauseButton()).fetchSemanticsNodes().singleOrNull()?.config?.getOrNull(SemanticsProperties.StateDescription) == heard }
        assertEquals(
            LiveRegionMode.Polite,
            onNode(pauseButton()).fetchSemanticsNode().config.getOrNull(SemanticsProperties.LiveRegion),
            "The part heard is not announced as the backing starts.",
        )
        onNode(pauseButton()).performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
    }

    @Test
    fun `with the metronome off the backing keeps its own play from the start and pause`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        extraPreferences = mapOf("isMetronomeEnabled" to JsonPrimitive(false)),
    ) {
        openSong()
        // There before anything plays rather than popping in as it starts.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(fromStartButton()).fetchSemanticsNodes().isNotEmpty() }
        tap(fromStartButton())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(pauseButton()).fetchSemanticsNodes().isNotEmpty() }
        onNode(pauseButton()).performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(resumeButton()).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `switching the dock’s metronome off in the Preferences leaves the song’s backing playing with no click`() = runAppTest {
        tap(hasText(RISING_SUN_TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(fromStartButton()).fetchSemanticsNodes().isNotEmpty() }
        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        // Started over the click, the backing joins it, its clicks sounding.
        onNode(fromStartButton()).performSemanticsAction(SemanticsActions.OnClick)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { playingPattern(metronome)?.accompaniment != null }
        assertTrue(playingPattern(metronome)?.isClickSounding == true, "The backing did not join the click.")
        metronome.beat(beatIndex = 0, accompanimentBar = RISING_SUN_VERSE_BAR)

        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.settings_preferences)) and hasClickAction())
        val songPage = hasContentDescription(string(Res.string.preferences_page_song)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        if (onAllNodes(songPage).fetchSemanticsNodes().isNotEmpty()) tap(songPage)
        val dockMetronome = hasText(string(Res.string.settings_dock_metronome_description)) and hasClickAction()
        onNode(dockMetronome).performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { playingPattern(metronome)?.isClickSounding == false }
        assertTrue(playingPattern(metronome)?.accompaniment != null, "Switching the dock's metronome off stopped the backing.")
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(dockMetronome).fetchSemanticsNodes().isEmpty() }
        onNode(pauseButton()).assertExists("The backing's own button went with the dock's metronome.")
        onNode(pauseButton()).performSemanticsAction(SemanticsActions.OnClick)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Stopped }
        mainClock.advanceTimeBy(1_000)
        assertTrue(metronome.playback.value is MetronomePlayback.Stopped, "A click was left playing once the backing stopped.")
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

    private fun playingPattern(metronome: SilentMetronome) = (metronome.playback.value as? MetronomePlayback.Playing)?.pattern

    private fun AppTestScope.openSong() {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().isNotEmpty() || backingOff() }
    }

    /** Whether the song's screen is up with no backing offered, which a test with backing tracks off waits for. */
    private fun AppTestScope.backingOff() = onAllNodes(hasText("Down by the", substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun AppTestScope.playButton() = hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction()

    private fun AppTestScope.pauseButton() = hasContentDescription(string(Res.string.song_details_backing_pause)) and hasClickAction()

    private fun AppTestScope.resumeButton() = hasContentDescription(string(Res.string.song_details_backing_resume)) and hasClickAction()

    private fun AppTestScope.fromStartButton() = hasContentDescription(string(Res.string.song_details_backing_play_from_start)) and hasClickAction()

    private fun AppTestScope.styleChip() =
        hasContentDescription(text(Res.string.song_details_backing_style, string(Res.string.backing_style_automatic))) and hasClickAction()

    private fun AppTestScope.screen() = onRoot().captureToImage().toPixelMap().let { pixels ->
        IntArray(pixels.width * pixels.height) { pixels.buffer[it] }.toList()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L

        /** A bar of House of the Rising Sun's first verse, after its picking pattern and its intro. */
        const val RISING_SUN_VERSE_BAR = 20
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
