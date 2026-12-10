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

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_actions
import com.pandulapeter.campfire.presentation.resources.backing_add_section
import com.pandulapeter.campfire.presentation.resources.backing_save_as_new
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.chart_from_chords
import com.pandulapeter.campfire.presentation.resources.chart_from_chords_show
import com.pandulapeter.campfire.presentation.resources.chart_from_chords_suggestion
import com.pandulapeter.campfire.presentation.resources.create
import com.pandulapeter.campfire.presentation.resources.metronome_tempo_slider
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_editor_section_chorus
import com.pandulapeter.campfire.presentation.resources.song_editor_section_verse
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The editor's Visual pane, beyond a plain Save: a song with chords but no grid is offered Chart from chords at the head
 * of its chart, never opened by itself, one
 * section per sung section shown in the song, or one hidden grid per chord sequence, which only Save writes into the
 * file; and Save as new keeps a groove of it.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorBackingSavingTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `Visual opens with no sheet on a song with chords and no grid and offers Chart from chords at the head of its chart`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to CHORDS_ONLY.encodeToByteArray()),
    ) {
        openEditBacking()
        waitForIdle()
        assertTrue(onAllNodes(inSheet).fetchSemanticsNodes().isEmpty(), "A sheet opened by itself over the Visual pane.")
        onNode(hasText(string(Res.string.chart_from_chords_suggestion))).assertExists("Chart from chords was not offered.")
        openChartFromChords()
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertEquals(CHORDS_ONLY, songFile().readText())
        onNode(hasText(string(Res.string.chart_from_chords_suggestion))).assertExists("The offer left with the sheet put away.")
    }

    @Test
    fun `Chart from chords makes a section of each sung section and only Save writes them`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to CHORDS_ONLY.encodeToByteArray()),
    ) {
        openEditBacking()
        openChartFromChords()
        tap(hasText(string(Res.string.chart_from_chords_show)) and inSheet)
        tap(hasText(string(Res.string.create)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(saveButton() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(CHORDS_ONLY, songFile().readText())
        tap(saveButton())
        waitForLibrary { songFile().readText() != CHORDS_ONLY }
        val verse = string(Res.string.song_editor_section_verse)
        val chorus = string(Res.string.song_editor_section_chorus)
        val saved = songFile().readText()
        assertEquals(listOf(verse, chorus, chorus), ChordProGridSections.sectionsOf(saved).map { it.label }, saved)
        assertTrue(saved.indexOf("{start_of_grid") < saved.indexOf("{start_of_verse}"), "The chart is not above the song:\n$saved")
    }

    @Test
    fun `Chart from chords with the chart not shown writes one hidden grid for the sections of one chord sequence`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to REPEATED_VERSES.encodeToByteArray()),
    ) {
        openEditBacking()
        openChartFromChords()
        tap(hasText(string(Res.string.create)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(saveButton() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        tap(saveButton())
        waitForLibrary { songFile().readText() != REPEATED_VERSES }
        val saved = songFile().readText()
        val grids = ChordProGridSections.sectionsOf(saved)
        assertEquals(listOf(true, true), grids.map { it.isHidden }, saved)
        assertEquals(listOf(0, 0, 1), ChordProSungSections.sectionsOf(saved).map { it.grid }, saved)
    }

    @Test
    fun `Save as new keeps the style a song names as a groove and leaves the song as it was`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to WITH_GRID.encodeToByteArray()),
    ) {
        openEditBacking()
        tap(hasContentDescription(string(Res.string.backing_actions)) and hasClickAction())
        tap(hasText(string(Res.string.backing_save_as_new)) and hasClickAction() and hasAnyAncestor(isPopup()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and inSheet).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasSetTextAction() and inSheet).performTextReplacement(GROOVE)
        tap(hasText(string(Res.string.save)) and hasClickAction() and inSheet)
        waitForLibrary { grooveFiles().any { "label=\"$GROOVE\"" in it.readText() } }
        assertTrue(grooveFiles().all { "{x_campfire_track" in it.readText() }, "The groove keeps no track.")
        assertEquals(WITH_GRID, songFile().readText())
    }

    @Test
    fun `the tempo slider of the Visual pane sets the song’s tempo, which Save writes into the file`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to WITH_GRID.encodeToByteArray()),
    ) {
        openEditBacking()
        unfoldGrooveAndTempo()
        val slider = hasContentDescription(string(Res.string.metronome_tempo_slider))
        onNode(slider).performScrollTo()
        listOf(100f, 140f).forEach { bpm ->
            onNode(slider).performSemanticsAction(SemanticsActions.SetProgress) { val _ = it(bpm) }
        }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(saveButton() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(WITH_GRID, songFile().readText())
        tap(saveButton())
        waitForLibrary { songFile().readText() != WITH_GRID }
        val saved = songFile().readText()
        assertTrue("{tempo: 140}" in saved && "{tempo: 100}" !in saved, "The slider’s last tempo is not the song’s:\n$saved")
    }

    private fun AppTestScope.openEditBacking() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_add_section))).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Opens Chart from chords from the line offering it at the head of the chart, never opened by itself. */
    private fun AppTestScope.openChartFromChords() {
        val offer = hasText(string(Res.string.chart_from_chords)) and hasClickAction() and !inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(offer).fetchSemanticsNodes().isNotEmpty() }
        tap(offer)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.chart_from_chords)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.saveButton() = hasContentDescription(string(Res.string.save)) and hasClickAction() and !inSheet

    private fun AppTestScope.songFile() = File(library, SONG_PATH)

    private fun AppTestScope.grooveFiles() = File(library, "grooves").listFiles().orEmpty().filter { it.name.endsWith(".groove") }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire chart backing test"
        const val SONG_PATH = "songs/campfire_tests-editor_backing_saving.cho"
        const val GROOVE = "Campfire song groove"
        val CHORDS_ONLY = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_verse}
            [G]Down by the [C]water
            {end_of_verse}

            {start_of_chorus}
            [D]Sing it [G]loud
            {end_of_chorus}

            {chorus}
        """.trimIndent() + "\n"
        val REPEATED_VERSES = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_verse}
            [G]Down by the [C]water
            {end_of_verse}

            {start_of_verse}
            [G]Up on the [C]hill
            {end_of_verse}

            {start_of_chorus}
            [D]Sing it [G]loud
            {end_of_chorus}
        """.trimIndent() + "\n"
        val WITH_GRID = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {x_campfire_groove: boom-chuck}

            {start_of_grid: label="Verse"}
            | G . . . | C . . . |
            {end_of_grid}

            [G]Down by the [C]water
        """.trimIndent() + "\n"
    }
}
