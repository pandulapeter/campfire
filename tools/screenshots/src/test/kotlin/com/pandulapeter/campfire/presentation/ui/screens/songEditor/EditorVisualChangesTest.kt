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
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_section
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.library_key_up
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_increase
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add
import com.pandulapeter.campfire.presentation.resources.visual_add_tempo_change
import com.pandulapeter.campfire.presentation.resources.visual_change_key_change
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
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
        tap(hasContentDescription(string(Res.string.visual_change_key_change, "+2")) and hasClickAction())
        tap(hasContentDescription(string(Res.string.library_key_up)) and hasClickAction() and inSheet)
        closeSheet()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_change_key_change, "+3")) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        save()
        assertTrue("$SECOND_LINE\n{transpose: +3}\n" in songFile().readText(), songFile().readText())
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

    private fun runChangesTest(block: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_add_section))).fetchSemanticsNodes().isNotEmpty() }
        block()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val CHORD_INSET = 4f
        const val TITLE = "Campfire changes test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_changes.cho"
        const val VERSE_LINE = "[G]Paper boat on the river"
        const val SECOND_LINE = "[C]Drifting down to the sea"
        val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n{tempo: 100}\n\n{start_of_verse}\n$VERSE_LINE\n$SECOND_LINE\n{transpose: +2}\nPlain words\n{end_of_verse}\n"
    }
}
