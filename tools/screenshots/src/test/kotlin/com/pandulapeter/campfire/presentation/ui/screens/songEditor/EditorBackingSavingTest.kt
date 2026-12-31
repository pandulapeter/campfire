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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_actions
import com.pandulapeter.campfire.presentation.resources.backing_add
import com.pandulapeter.campfire.presentation.resources.backing_add_everywhere
import com.pandulapeter.campfire.presentation.resources.backing_add_everywhere_suggestion
import com.pandulapeter.campfire.presentation.resources.style_default_named
import com.pandulapeter.campfire.presentation.resources.style_save_to_yours
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The editor's Visual pane, beyond a plain Save: a song with chords but no grid is offered Add backing to every section
 * at the head of its chart and on each part's head, nothing done by itself; a part's Add backing writes a hidden grid of
 * its chords that it is played over, turning into its play and style chips, and the offer for every section one per
 * chord sequence, which only Save writes into the file; the style sheet's Save style as new… keeps a style of it; and
 * nothing is pinned over the pane, no menu among it.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorBackingSavingTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a part’s Add backing gives it hidden bars of its chords in place and only Save writes them`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to CHORDS_ONLY.encodeToByteArray()),
    ) {
        openEditBacking()
        waitForIdle()
        assertTrue(onAllNodes(inSheet).fetchSemanticsNodes().isEmpty(), "A sheet opened by itself over the Visual pane.")
        onNode(hasText(string(Res.string.backing_add_everywhere_suggestion))).assertExists("Add backing to every section was not offered.")
        // The verse and the chorus each have one, the recall none: it plays what its chorus plays.
        val chips = addBackingChip()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(chips).fetchSemanticsNodes().size == 2 }
        onAllNodes(chips)[0].performClick()
        // The bars are named before they are written, the name offered selected, so that what is typed replaces it.
        onNode(hasSetTextAction() and isFocused() and inSheet).performTextInput(BARS_NAME)
        tap(hasText(string(Res.string.done)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(chips).fetchSemanticsNodes().size == 1 }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_add_everywhere_suggestion))).fetchSemanticsNodes().isEmpty() }
        assertEquals(CHORDS_ONLY, songFile().readText())
        tap(saveButton())
        waitForLibrary { songFile().readText() != CHORDS_ONLY }
        val saved = songFile().readText()
        assertEquals(listOf(true to BARS_NAME), ChordProGridSections.sectionsOf(saved).map { it.isHidden to it.label }, saved)
        assertEquals(listOf(0, null), ChordProSungSections.sectionsOf(saved).filterNot { it.isRecall }.map { it.grid }, saved)
        assertTrue("| G | C |" in saved, "A chord of a two-chord line does not take a bar:\n$saved")
        assertTrue("x_campfire_style" !in saved, "Add backing wrote a style line:\n$saved")
    }

    @Test
    fun `Add backing to every section writes one hidden grid for the sections of one chord sequence`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to REPEATED_VERSES.encodeToByteArray()),
    ) {
        openEditBacking()
        val offer = hasText(string(Res.string.backing_add_everywhere)) and hasClickAction() and !inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(offer).fetchSemanticsNodes().isNotEmpty() }
        tap(offer)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(addBackingChip()).fetchSemanticsNodes().isEmpty() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(saveButton() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(REPEATED_VERSES, songFile().readText())
        tap(saveButton())
        waitForLibrary { songFile().readText() != REPEATED_VERSES }
        val saved = songFile().readText()
        val grids = ChordProGridSections.sectionsOf(saved)
        assertEquals(listOf(true, true), grids.map { it.isHidden }, saved)
        assertEquals(listOf(0, 0, 1), ChordProSungSections.sectionsOf(saved).map { it.grid }, saved)
    }

    @Test
    fun `the offer over the song folds away as it is pressed and an Undo brings it back there`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to CHORDS_ONLY.encodeToByteArray()),
    ) {
        openEditBacking()
        val offer = hasText(string(Res.string.backing_add_everywhere_suggestion))
        fun offerHeight() = onAllNodes(offer).fetchSemanticsNodes().firstOrNull()?.boundsInRoot?.height
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { offerHeight() != null }
        waitForIdle()
        val height = checkNotNull(offerHeight())
        val place = onNode(offer).fetchSemanticsNode().positionInRoot.y
        mainClock.autoAdvance = false
        onNode(hasText(string(Res.string.backing_add_everywhere)) and hasClickAction() and !inSheet).performClick()
        val heights = buildList {
            repeat(FOLDING_FRAMES) {
                mainClock.advanceTimeByFrame()
                add(offerHeight())
            }
        }
        mainClock.autoAdvance = true
        assertTrue(heights.any { it != null && it > 0f && it < height }, "The offer went without folding: $heights of $height.")
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { offerHeight() == null }
        tap(hasContentDescription(string(Res.string.song_editor_undo)) and hasClickAction() and isEnabled())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { offerHeight() != null }
        waitForIdle()
        assertEquals(place, onNode(offer).fetchSemanticsNode().positionInRoot.y)
    }

    @Test
    fun `the style sheet’s Save as new keeps the style a song names as a style and leaves the song as it was`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to WITH_GRID.encodeToByteArray()),
    ) {
        openEditBacking()
        // The Style part's pill, the first of the song's styles named on the pane.
        onAllNodes(hasText(text(Res.string.style_default_named, STYLE)) and hasClickAction() and !inSheet).onFirst().performClick()
        val saveAsNew = hasContentDescription(string(Res.string.style_save_to_yours)) and hasClickAction() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(saveAsNew).fetchSemanticsNodes().isNotEmpty() }
        tap(saveAsNew)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and inSheet).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(hasSetTextAction() and inSheet).onLast().performTextReplacement(SAVED_STYLE)
        onAllNodes(hasText(string(Res.string.save)) and hasClickAction() and inSheet).onLast().performClick()
        waitForLibrary { styleFiles().any { "label=\"$SAVED_STYLE\"" in it.readText() } }
        assertTrue(styleFiles().all { "{x_campfire_track" in it.readText() }, "The style keeps no track.")
        assertEquals(WITH_GRID, songFile().readText())
    }

    @Test
    fun `the Visual pane has no menu of its own over a song`() = runAppTest(libraryFiles = mapOf(SONG_PATH to WITH_GRID.encodeToByteArray())) {
        openEditBacking()
        waitForIdle()
        assertTrue(
            onAllNodes(hasContentDescription(string(Res.string.backing_actions))).fetchSemanticsNodes().isEmpty(),
            "The Visual pane showed the Backing screen's menu.",
        )
    }

    private fun AppTestScope.openEditBacking() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
    }

    /** A part's Add backing on the pane's song, never a sheet's. */
    private fun AppTestScope.addBackingChip() = hasText(string(Res.string.backing_add)) and hasClickAction() and !inSheet

    private fun AppTestScope.saveButton() = hasContentDescription(string(Res.string.save)) and hasClickAction() and !inSheet

    private fun AppTestScope.songFile() = File(library, SONG_PATH)

    private fun AppTestScope.styleFiles() = File(library, "styles").listFiles().orEmpty().filter { it.name.endsWith(".style") }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L

        /** More than the offer takes to fold away. */
        const val FOLDING_FRAMES = 60

        const val TITLE = "Campfire chart backing test"
        const val SONG_PATH = "songs/campfire_tests-editor_backing_saving.cho"
        const val SAVED_STYLE = "Campfire song style"
        const val STYLE = "Boom-chuck"
        const val BARS_NAME = "Riff"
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
            {x_campfire_style: boom-chuck}

            {start_of_grid: label="Verse"}
            | G . . . | C . . . |
            {end_of_grid}

            [G]Down by the [C]water
        """.trimIndent() + "\n"
    }
}
