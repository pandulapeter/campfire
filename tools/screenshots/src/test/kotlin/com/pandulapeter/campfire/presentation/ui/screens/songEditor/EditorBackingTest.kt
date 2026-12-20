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
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_editor_discard
import com.pandulapeter.campfire.presentation.resources.song_editor_section_bridge
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.song_editor_unsaved_changes_confirmation
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.resources.visual_bars
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonNull
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The editor's Visual pane, picked over the song's text: an edit there is the editor's own, written by its
 * Save with every other line kept (a section added landing after the chorus whose grid is the song's last), taken back
 * by the bar's Undo, thrown away by the editor's Discard, and kept by its draft across a second start.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorBackingTest {

    @Test
    fun `Discard leaves the song’s file as it was`() = runAppTest(libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray())) {
        openBacking()
        addBridge()
        pressBack()
        onNode(hasText(string(Res.string.song_editor_unsaved_changes_confirmation))).assertExists("Leaving with changes asked nothing.")
        tap(hasText(string(Res.string.song_editor_discard)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isEmpty() }
        assertEquals(SONG, songFile().readText())
    }

    @Test
    fun `an edit survives a second start as the editor’s draft on the Visual pane last picked and the song’s file is left as it was`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openBacking()
        addBridge()
        waitForIdle()

        restart()
        // The draft reopens the editor as any draft does, on Visual, the editor last picked.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(saveButton() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(sectionOf(bridge)).fetchSemanticsNodes().size == 2 }
        assertEquals(SONG, songFile().readText())
    }

    @Test
    fun `Save writes a section added on the Visual pane after the chorus holding the last grid and keeps every other line`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openBacking()
        addBridge()
        tap(saveButton())
        waitForLibrary { songFile().readText() != SONG }
        val saved = songFile().readText()
        assertKeepsEveryLineOfTheSong(saved)
        val lines = saved.lines()
        val added = lines.indexOfFirst { it.startsWith("{start_of_grid") && bridge in it }
        assertTrue(added > lines.indexOf("{end_of_chorus}"), "The section was added inside the chorus:\n$saved")
        assertTrue(added < lines.indexOf("{start_of_bridge}"), "The section was not added after the chorus:\n$saved")
        assertFalse("{tempo" in saved, "Save wrote a tempo into the song:\n$saved")
    }

    @Test
    fun `the bar’s Undo takes back a section added on the Visual pane`() = runAppTest(libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray())) {
        openBacking()
        addBridge()
        tap(hasContentDescription(string(Res.string.song_editor_undo)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(sectionOf(bridge)).fetchSemanticsNodes().size == 1 }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(saveButton() and isEnabled()).fetchSemanticsNodes().isEmpty() }
        assertTrue(ChordProGridSections.sectionsOf(songFile().readText()).none { it.label == bridge })
    }

    @Test
    fun `a player who never picked a pane is shown Visual and one who picked Text gets it back at a second start`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        // A null reads as a missing key: the device has never picked a pane.
        extraPreferences = mapOf("isEditorVisualShown" to JsonNull),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        tap((hasText(string(Res.string.backing_view_text)) or hasContentDescription(string(Res.string.backing_view_text))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { storedPreferences()["isEditorVisualShown"]?.toString() == "false" }
        restart()
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        waitForIdle()
        assertTrue(onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isEmpty(), "Text picked, the editor opened on Visual.")
    }

    private fun AppTestScope.openBacking() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Adds a Bridge of bars after the chorus from its line's Add, which the editor's text holds once it is written. */
    private fun AppTestScope.addBridge() {
        onNode(hasContentDescription(CHORUS_LINE)).performScrollTo().performTouchInput { click(Offset(CHORD_INSET, height - CHORD_INSET)) }
        val inMenu = hasAnyAncestor(isPopup())
        val add = string(Res.string.visual_add)
        // The line's own Add, the first of the page.
        onAllNodes((hasText(add) or hasContentDescription(add)) and hasClickAction() and !inMenu).onFirst().performScrollTo().performClick()
        waitForIdle()
        tap(hasText(string(Res.string.visual_bars)) and hasClickAction() and inMenu)
        tap(hasText(bridge) and hasClickAction() and inMenu)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(saveButton() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        // The song's own bridge has a head of that name too, so the section added is the second.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(sectionOf(bridge)).fetchSemanticsNodes().size == 2 }
    }

    private fun AppTestScope.sectionOf(label: String) = hasContentDescription(text(Res.string.backing_section_edit, label))

    private fun AppTestScope.saveButton() = hasContentDescription(string(Res.string.save)) and hasClickAction()

    private val AppTestScope.bridge get() = string(Res.string.song_editor_section_bridge)

    private fun AppTestScope.songFile() = File(library, SONG_PATH)

    /** Asserts that every line of the song as it was is in [saved], in its order. */
    private fun assertKeepsEveryLineOfTheSong(saved: String) {
        val remaining = saved.lines().iterator()
        SONG.lines().forEach { line ->
            while (remaining.hasNext()) if (remaining.next() == line) return@forEach
            error("The saved song lost \"$line\":\n$saved")
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire editor backing test"
        const val SONG_PATH = "songs/campfire_tests-editor_backing.cho"
        const val CHORUS_LINE = "[D]Sing it [G]loud"
        const val CHORD_INSET = 4f
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {key: G}

            {start_of_verse}
            [G]Down by the [C]water
            {end_of_verse}

            {start_of_chorus}
            $CHORUS_LINE
            {start_of_grid: label="Chorus"}
            | D . . . | G . . . |
            {end_of_grid}
            {end_of_chorus}

            {start_of_bridge}
            [Em]Quiet now
            {end_of_bridge}
        """.trimIndent() + "\n"
    }
}
