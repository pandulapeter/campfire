/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_section
import com.pandulapeter.campfire.presentation.resources.backing_chart
import com.pandulapeter.campfire.presentation.resources.backing_groove_save_over
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.edit_backing
import com.pandulapeter.campfire.presentation.resources.edit_backing_changed_title
import com.pandulapeter.campfire.presentation.resources.edit_backing_unsaved_changes_confirmation
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_editor_discard
import com.pandulapeter.campfire.presentation.resources.song_editor_section_bridge
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Edit backing, opened from a song's menu: Discard leaves the file as it was; Save writes the grids alone, every other
 * line kept, a section added landing after the chorus whose grid is the song's last; a file changed meanwhile is asked
 * about before it is written over; and the working text survives a second start.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditBackingTest {

    @Test
    fun `Discard leaves the song’s file as it was`() = runAppTest(libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray())) {
        openEditBacking()
        addBridge()
        pressBack()
        onNode(hasText(string(Res.string.edit_backing_unsaved_changes_confirmation))).assertExists("Leaving with changes asked nothing.")
        tap(hasText(string(Res.string.song_editor_discard)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.edit_backing))).fetchSemanticsNodes().isEmpty() }
        assertEquals(SONG, songFile().readText())
        waitForLibrary { !workingTextFile().exists() }
    }

    @Test
    fun `Save writes a section added after the chorus holding the last grid and keeps every other line`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openEditBacking()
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
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(saveButton() and isEnabled()).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `a file changed since Edit backing opened it is asked about before Save writes over it`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openEditBacking()
        addBridge()
        songFile().writeText("$SONG\n$CHANGED_LINE\n")
        tap(saveButton())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.edit_backing_changed_title))).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(CHANGED_LINE in songFile().readText(), "The changed file was written over unasked.")
        tap(hasText(string(Res.string.backing_groove_save_over)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitForLibrary { CHANGED_LINE !in songFile().readText() }
        assertTrue(ChordProGridSections.sectionsOf(songFile().readText()).any { it.label == bridge }, "Save over it did not write the section added.")
    }

    @Test
    fun `the working text survives a second start and the song’s file is left as it was`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openEditBacking()
        addBridge()
        waitForLibrary { workingTextFile().takeIf { it.exists() }?.readText()?.contains(bridge) == true }

        restart()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.edit_backing))).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(saveButton() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasContentDescription(text(Res.string.backing_section_edit, bridge))).performScrollTo().assertExists("The section added is gone after a second start.")
        assertEquals(SONG, songFile().readText())
    }

    private fun AppTestScope.openEditBacking() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.edit_backing)) and hasClickAction() and hasAnyAncestor(isPopup()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_chart))).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Adds a Bridge from the chart's Add section, which the working text holds once it is written. */
    private fun AppTestScope.addBridge() {
        val addSection = hasText(string(Res.string.backing_add_section)) and hasClickAction()
        onNode(addSection).performScrollTo()
        tap(addSection)
        tap(hasText(bridge) and hasClickAction() and hasAnyAncestor(isPopup()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(saveButton() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.saveButton() = hasContentDescription(string(Res.string.save)) and hasClickAction()

    private val AppTestScope.bridge get() = string(Res.string.song_editor_section_bridge)

    private fun AppTestScope.songFile() = File(library, SONG_PATH)

    private fun AppTestScope.workingTextFile() = File(dataDirectory, "preferences/song-backing.json")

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
        const val TITLE = "Campfire backing test"
        const val SONG_PATH = "songs/campfire_tests-edit_backing.cho"
        const val CHANGED_LINE = "# Changed by sync"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {key: G}

            {start_of_verse}
            [G]Down by the [C]water
            {end_of_verse}

            {start_of_chorus}
            [D]Sing it [G]loud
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
