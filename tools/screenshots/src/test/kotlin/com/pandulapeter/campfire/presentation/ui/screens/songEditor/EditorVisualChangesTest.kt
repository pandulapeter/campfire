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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.localization.isolatedLeftToRight
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.library_key_up
import com.pandulapeter.campfire.presentation.resources.metronome_time_signature
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_green
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_red
import com.pandulapeter.campfire.presentation.resources.song_details_capo
import com.pandulapeter.campfire.presentation.resources.song_details_key_change
import com.pandulapeter.campfire.presentation.resources.song_details_playing_edit
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_decrease
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_increase
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_capo
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_chord_color
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_key
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_tempo
import com.pandulapeter.campfire.presentation.resources.song_editor_section_bridge
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.resources.visual_add_tempo_change
import com.pandulapeter.campfire.presentation.resources.visual_change_chord_color
import com.pandulapeter.campfire.presentation.resources.visual_change_chord_color_ends
import com.pandulapeter.campfire.presentation.resources.visual_change_key_change
import com.pandulapeter.campfire.presentation.resources.visual_section
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The changes on the editor's Visual pane: Add's Tempo change under a selected line writes the tempo in force after it
 * and opens its sheet, whose stepper sets it; a key change is a chip whose sheet steps its semitones.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualChangesTest {

    private val inSheet = hasAnyAncestor(isDialog())
    private val inMenu = hasAnyAncestor(isPopup())

    @Test
    fun `Add’s Tempo change under a line writes the tempo in force after it and its sheet steps it`() = runChangesTest {
        onNode(hasContentDescription(VERSE_LINE)).performTouchInput { click(Offset(CHORD_INSET, height - CHORD_INSET)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and isFocused() and !inSheet).fetchSemanticsNodes().isNotEmpty() }
        val add = (hasText(string(Res.string.visual_add)) or hasContentDescription(string(Res.string.visual_add))) and hasClickAction() and !inSheet and !inMenu
        onAllNodes(add).onFirst().performTouchInput { click() }
        tap(hasText(string(Res.string.visual_add_tempo_change)) and inMenu)
        tap(hasContentDescription(string(Res.string.song_details_tempo_increase)) and hasClickAction() and inSheet)
        closeSheet()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.song_details_tempo, "101")) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        save()
        assertTrue("$VERSE_LINE\n{tempo: 101}\n$SECOND_LINE" in songFile().readText(), songFile().readText())
    }

    @Test
    fun `a key change’s sheet steps its semitones`() = runChangesTest {
        tap(hasContentDescription(string(Res.string.visual_change_key_change, "+2".isolatedLeftToRight())) and hasClickAction())
        tap(hasContentDescription(string(Res.string.library_key_up)) and hasClickAction() and inSheet)
        closeSheet()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_change_key_change, "+3".isolatedLeftToRight())) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        save()
        assertTrue("$SECOND_LINE\n{transpose: +3}\n" in songFile().readText(), songFile().readText())
    }

    @Test
    fun `the song’s tempo is set from the row over the song`() = runChangesTest {
        val name = onNode(hasText(string(Res.string.song_details_tempo, "100")) and !hasClickAction(), useUnmergedTree = true).fetchSemanticsNode()
        assertTrue(name.size.width > 0, "The tempo's chip is drawn empty.")
        tap(hasText(string(Res.string.song_details_tempo, "100")) and hasClickAction())
        tap(hasContentDescription(string(Res.string.song_details_tempo_increase)) and hasClickAction() and inSheet)
        closeSheet()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.song_details_tempo, "101")) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        save()
        assertEquals(SONG.replace("{tempo: 100}", "{tempo: 101}"), songFile().readText())
    }

    @Test
    fun `the row over the song steps the header’s tempo whatever the first grid plays at`() = runChangesTest(GRID_CHANGE_SONG) {
        tap(hasText(string(Res.string.song_details_tempo, "100")) and hasClickAction())
        tap(hasContentDescription(string(Res.string.song_details_tempo_decrease)) and hasClickAction() and inSheet)
        closeSheet()
        save()
        assertEquals(GRID_CHANGE_SONG.replace("{tempo: 100}", "{tempo: 99}"), songFile().readText())
    }

    @Test
    fun `the time signature and the capo open their sheets from the row over the song`() = runChangesTest {
        tap(hasText(string(Res.string.metronome_time_signature)) and hasClickAction())
        closeSheet()
        tap(hasText(string(Res.string.song_editor_insert_capo)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.song_details_playing_edit)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `a song that has a capo has no chip for it as its key card names it`() = runChangesTest(SONG.replace("{tempo: 100}", "{capo: 2}")) {
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.song_editor_insert_tempo)) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasText(string(Res.string.song_editor_insert_capo)) and hasClickAction()).assertDoesNotExist()
        onNode(hasText(string(Res.string.song_details_capo, 2)) and hasClickAction()).assertDoesNotExist()
    }

    @Test
    fun `a tempo change is added in the gap between two parts`() = runChangesTest {
        openGap(1)
        tap(hasText(string(Res.string.visual_add_tempo_change)) and inMenu)
        tap(hasContentDescription(string(Res.string.song_details_tempo_increase)) and hasClickAction() and inSheet)
        closeSheet()
        val chip = hasContentDescription(string(Res.string.song_details_tempo, "101")) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(chip).fetchSemanticsNodes().isNotEmpty() }
        // The chip opens the change's sheet again, and the part's head says nothing of it a second time.
        tap(chip)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.song_details_tempo_increase)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
        closeSheet()
        assertEquals(0, onAllNodes(hasText(string(Res.string.song_details_tempo, "101")) and !hasClickAction()).fetchSemanticsNodes().size)
        save()
        assertEquals(SONG.replace("{start_of_chorus}", "{tempo: 101}\n{start_of_chorus}"), songFile().readText())
    }

    @Test
    fun `a section is added in the gap between two parts and no change over the first one`() = runChangesTest {
        openGap(0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.visual_section)) and inMenu).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(0, onAllNodes(hasText(string(Res.string.visual_add_tempo_change)) and inMenu).fetchSemanticsNodes().size)
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inMenu).fetchSemanticsNodes().isEmpty() }
        openGap(1)
        tap(hasText(string(Res.string.visual_section)) and inMenu)
        tap(hasText(string(Res.string.song_editor_section_bridge)) and hasClickAction() and inMenu)
        save()
        val text = songFile().readText()
        assertTrue(text.indexOf("{start_of_bridge}") in text.indexOf("{end_of_verse}")..text.indexOf("{start_of_chorus}"), text)
    }

    @Test
    fun `a time signature, a key, and a chord colour are chips whose sheets set them`() = runChangesTest(SETTINGS_SONG) {
        tap(hasContentDescription("3/4") and hasClickAction() and !inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.metronome_time_signature)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText("6/8") and hasClickAction() and inSheet)
        closeSheet()
        // The stepper over the song, which draws no text of its own to a reader, is in E too.
        val keyChip = text(Res.string.song_details_key_change, "E")
        tap(hasContentDescription(keyChip) and hasText(keyChip) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.song_editor_insert_key)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
        tap(hasContentDescription(string(Res.string.library_key_up)) and hasClickAction() and inSheet)
        closeSheet()
        val red = string(Res.string.settings_user_interface_theme_color_red)
        tap(hasContentDescription(text(Res.string.visual_change_chord_color, red)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.song_editor_insert_chord_color)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText(string(Res.string.settings_user_interface_theme_color_green)) and hasClickAction() and inSheet)
        closeSheet()
        assertEquals(1, onAllNodes(hasContentDescription(string(Res.string.visual_change_chord_color_ends)) and hasClickAction()).fetchSemanticsNodes().size)
        save()
        val expected = SETTINGS_SONG.replace("{time: 3/4}", "{time: 6/8}").replace("{key: E}", "{key: F}").replace("{chordcolour: red}", "{chordcolour: green}")
        assertEquals(expected, songFile().readText())
    }

    /** Opens Add in the gap over the part at [index]. */
    private fun AppTestScope.openGap(index: Int) {
        onAllNodes(hasContentDescription(string(Res.string.visual_add_here)) and hasClickAction())[index].performScrollTo().performClick()
    }

    private fun AppTestScope.closeSheet() {
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isNotEmpty() }
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
    }

    /** Saves the working text and waits for the song's file to hold it. */
    private fun AppTestScope.save() {
        val before = songFile().readText()
        tap(hasContentDescription(string(Res.string.save)) and hasClickAction() and isEnabled() and !inSheet)
        waitForLibrary { songFile().readText() != before }
    }

    private fun AppTestScope.songFile() = File(library, SONG_PATH)

    private fun runChangesTest(song: String = SONG, block: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to song.encodeToByteArray()),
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
        const val CHORD_INSET = 4f
        const val TITLE = "Campfire changes test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_changes.cho"
        const val VERSE_LINE = "[G]Paper boat on the river"
        const val SECOND_LINE = "[C]Drifting down to the sea"
        val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n{tempo: 100}\n\n{start_of_verse}\n$VERSE_LINE\n$SECOND_LINE\n{transpose: +2}\nPlain words\n{end_of_verse}\n\n{start_of_chorus}\n[F]Home again\n{end_of_chorus}\n"
        val SETTINGS_SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n{tempo: 100}\n\n{start_of_verse}\n$VERSE_LINE\n{time: 3/4}\n$SECOND_LINE\n{key: E}\nPlain words\n{chordcolour: red}\n[F]Home again\n{chordcolour}\n[G]Last line\n{end_of_verse}\n"
        val GRID_CHANGE_SONG = "$SONG\n{tempo: 140}\n{start_of_grid}\n| G . . . | C . . . |\n{end_of_grid}\n"
    }
}
