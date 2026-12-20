/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.playing

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.back
import com.pandulapeter.campfire.presentation.resources.song_details_capo_increase
import com.pandulapeter.campfire.presentation.resources.song_details_dock_tempo
import com.pandulapeter.campfire.presentation.resources.song_details_overrides_move
import com.pandulapeter.campfire.presentation.resources.song_details_song_file_not_written
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_increase
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_reset
import com.pandulapeter.campfire.presentation.resources.song_details_transpose_up
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.openPlayingSheet
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.openTempoSheet
import com.pandulapeter.campfire.screenshots.opensTempoSheet
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import org.jetbrains.compose.resources.StringResource
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class SaveToSongTest {

    @Test
    fun `a tempo saved from the Tempo sheet is the file’s and stays once the song is opened again`() = runAppTest {
        openSong()
        openTempoSheet()
        onNode(saveToSong()).assertDoesNotExist()
        tap(hasContentDescription(string(Res.string.song_details_tempo_increase)))
        tap(saveToSong())
        waitForLibrary { "{tempo: 237}" in songText() }
        waitUntil { onAllNodes(saveToSong()).fetchSemanticsNodes().isEmpty() }
        // The value reads as the song's own again: no reset is offered.
        onNode(hasContentDescription(string(Res.string.song_details_tempo_reset)) and hasClickAction()).assertDoesNotExist()
        assertEquals("237", stateOf(Res.string.song_details_tempo_increase).substringBefore(' '))
        reopenSong()
        openTempoSheet()
        assertEquals("237", stateOf(Res.string.song_details_tempo_increase).substringBefore(' '))
        onNode(saveToSong()).assertDoesNotExist()
    }

    @Test
    fun `a transposition and a capo saved from the Playing sheet move the file’s chords and leave nothing to save`() = runAppTest {
        val before = songText()
        openSong()
        openPlayingSheet()
        onNode(saveToSong()).assertDoesNotExist()
        tap(hasContentDescription(string(Res.string.song_details_transpose_up)))
        tap(hasContentDescription(string(Res.string.song_details_capo_increase)))
        tap(saveToSong())
        waitForLibrary { songText() != before && "{capo: 1}" in songText() }
        waitUntil { onAllNodes(saveToSong()).fetchSemanticsNodes().isEmpty() && stateOf(Res.string.song_details_transpose_up).startsWith("0 ") }
        // Am, the song's first chord, a semitone up.
        assertFalse("[Am]" in songText(), songText())
        assertTrue("[A#m]" in songText() || "[Bbm]" in songText(), songText())
        reopenSong()
        openPlayingSheet()
        assertTrue(stateOf(Res.string.song_details_transpose_up).startsWith("0 "), stateOf(Res.string.song_details_transpose_up))
        onNode(saveToSong()).assertDoesNotExist()
    }

    @Test
    fun `Undo puts the song file and the transposition back`() = runAppTest {
        val before = songText()
        openSong()
        openPlayingSheet()
        tap(hasContentDescription(string(Res.string.song_details_transpose_up)))
        tap(saveToSong())
        waitForLibrary { songText() != before }
        tap(hasText(string(Res.string.song_editor_undo)) and hasClickAction())
        waitForLibrary { songText() == before }
        waitUntil { stateOf(Res.string.song_details_transpose_up).startsWith("+1 ") }
        onNode(saveToSong()).assertExists()
    }

    @Test
    fun `pressed twice within one frame the chords move once`() = runAppTest {
        openSong()
        openPlayingSheet()
        tap(hasContentDescription(string(Res.string.song_details_transpose_up)))
        val press = checkNotNull(onNode(saveToSong()).fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        runOnIdle {
            check(press())
            check(press())
        }
        waitForLibrary { "[Am]" !in songText() }
        waitUntil { onAllNodes(saveToSong()).fetchSemanticsNodes().isEmpty() }
        assertTrue("[A#m]" in songText() || "[Bbm]" in songText(), songText())
    }

    @Test
    fun `a refused move says that the file could not be written and leaves the button to try again uncovered`() = runAppTest {
        openSong()
        openPlayingSheet()
        tap(hasContentDescription(string(Res.string.song_details_capo_increase)))
        val shown = songText()
        // Changed behind the app's back, which a save never writes over.
        File(songsFolder, HOUSE_OF_THE_RISING_SUN).writeText("$shown\n")
        tap(saveToSong())
        val refusal = hasText(string(Res.string.song_details_song_file_not_written))
        waitUntil { onAllNodes(refusal).fetchSemanticsNodes().isNotEmpty() }
        assertEquals("$shown\n", songText())
        val message = onNode(refusal).fetchSemanticsNode().boundsInRoot
        val button = onNode(saveToSong()).fetchSemanticsNode().boundsInRoot
        assertFalse(message.overlaps(button), "The message at $message covers the button at $button.")
        // The refusal had the app read the file again, so the next press is about what it holds now.
        tap(saveToSong())
        waitForLibrary { "{capo: 1}" in songText() }
    }

    @Test
    fun `with the metronome alone in the dock its adjusted tempo is moved into the file from the menu’s Tempo`() = runAppTest(extraPreferences = METRONOME_ALONE) {
        openSong()
        onNode(opensTempoSheet()).assertDoesNotExist()
        tap(hasContentDescription(string(Res.string.song_details_tempo_increase)))
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.song_details_dock_tempo)) and hasClickAction())
        tap(saveToSong())
        waitForLibrary { "{tempo: 237}" in songText() }
    }

    @Test
    fun `with a tempo chip in the dock the menu does not offer the Tempo sheet again`() = runAppTest {
        openSong()
        onNode(opensTempoSheet()).assertExists()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        onNode(hasText(string(Res.string.songs_edit_song)) and hasClickAction()).assertExists()
        onNode(hasText(string(Res.string.song_details_dock_tempo)) and hasClickAction()).assertDoesNotExist()
    }

    private fun AppTestScope.saveToSong() = hasText(string(Res.string.song_details_overrides_move)) and hasClickAction()

    private fun AppTestScope.songText() = File(songsFolder, HOUSE_OF_THE_RISING_SUN).readText()

    /** What a stepper reads, which its buttons carry as their state for a screen reader. */
    private fun AppTestScope.stateOf(button: StringResource) = onNodeWithContentDescription(string(button))
        .fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription).orEmpty()

    private fun AppTestScope.reopenSong() {
        pressBack()
        tap(hasContentDescription(string(Res.string.back)))
        openSong()
    }
}

/** A dock holding the metronome alone: neither diagrams, scale suggestions, nor the tuner's instrument card. */
private val METRONOME_ALONE = listOf("areChordDiagramsEnabled", "areScaleSuggestionsEnabled", "isDockTunerEnabled").associateWith { JsonPrimitive(false) }
