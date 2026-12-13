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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSectionTimings
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add
import com.pandulapeter.campfire.presentation.resources.backing_add_section
import com.pandulapeter.campfire.presentation.resources.backing_add_to
import com.pandulapeter.campfire.presentation.resources.backing_bars_style
import com.pandulapeter.campfire.presentation.resources.backing_hidden_note
import com.pandulapeter.campfire.presentation.resources.backing_new_bars
import com.pandulapeter.campfire.presentation.resources.backing_no_backing
import com.pandulapeter.campfire.presentation.resources.backing_offer_similar
import com.pandulapeter.campfire.presentation.resources.backing_play_over
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_section_times
import com.pandulapeter.campfire.presentation.resources.backing_section_untitled
import com.pandulapeter.campfire.presentation.resources.backing_show_in_song
import com.pandulapeter.campfire.presentation.resources.backing_sung_matching
import com.pandulapeter.campfire.presentation.resources.backing_sung_similar
import com.pandulapeter.campfire.presentation.resources.backing_sung_suggestion_action
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The editor's Visual pane as a song's parts: the suggestion sings every verse matching the intro over it in one press; a
 * lyric section's Add backing writes a hidden grid, marked on the chart and not drawn on the song's screen, which
 * Show in the song brings back.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorBackingSungTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `one press sings every verse with the intro’s chords over it`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openSong()
        openEditBacking()
        val action = hasText(text(Res.string.backing_sung_suggestion_action, INTRO)) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(action).fetchSemanticsNodes().isNotEmpty() }
        tap(action)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(action).fetchSemanticsNodes().isEmpty() }
        save()
        val saved = songFile().readText()
        val sections = ChordProSungSections.sectionsOf(saved)
        assertEquals(List(VERSES) { 0 } + null, sections.map { it.grid }, saved)
    }

    @Test
    fun `an unlabelled grid is titled after the section holding it on its head its sheet and the suggestion`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.replace("{start_of_grid: label=\"$INTRO\"}", "{start_of_intro: $OPENING}\n{start_of_grid}")
            .replace("{end_of_grid}\n", "{end_of_grid}\n{end_of_intro}\n").encodeToByteArray()),
    ) {
        openSong()
        openEditBacking()
        val suggestion = hasText("parts have", substring = true) and !inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(suggestion).fetchSemanticsNodes().isNotEmpty() }
        val text = onNode(suggestion).fetchSemanticsNode().config[SemanticsProperties.Text].joinToString()
        assertTrue(OPENING in text, "The suggestion names the grid otherwise than its section: $text")
        val pencil = hasContentDescription(text(Res.string.backing_section_edit, OPENING)) and hasClickAction() and !inSheet
        onAllNodes(pencil).onFirst().performScrollTo()
        onAllNodes(pencil).onFirst().performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(OPENING) and inSheet).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(onAllNodes(hasText(string(Res.string.backing_section_untitled, 1)) and inSheet).fetchSemanticsNodes().isEmpty(), "The grid's sheet is numbered.")
    }

    @Test
    fun `Add backing makes a hidden grid the song does not draw until it is shown in the song`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openSong()
        assertEquals(1, labelCount(), "The chorus's name is not drawn once before the edit.")
        openEditBacking()
        val chorusPencil = hasContentDescription(text(Res.string.backing_section_edit, CHORUS)) and hasClickAction()
        onNode(chorusPencil).performScrollTo()
        tap(chorusPencil)
        val ownBars = hasText(string(Res.string.backing_add)) and hasClickAction() and inSheet
        onNode(ownBars).performScrollTo()
        tap(ownBars)
        // The new bars are named first, the part's own name offered.
        tap(hasText(string(Res.string.done)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(saveButton() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertTrue(onAllNodes(hasText(string(Res.string.backing_hidden_note))).fetchSemanticsNodes().isNotEmpty(), "The hidden grid is not marked on the chart.")
        save()
        val saved = songFile().readText()
        val grid = ChordProGridSections.sectionsOf(saved).single { it.label == CHORUS }
        assertTrue(grid.isHidden, saved)
        assertEquals(grid.environment, ChordProSungSections.sectionsOf(saved).single { it.label == CHORUS }.grid, saved)

        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_add_section))).fetchSemanticsNodes().isEmpty() }
        assertEquals(1, labelCount(), "The hidden grid is drawn on the song's screen.")

        openEditBacking()
        // The hidden grid is named as its part, and drawn before it.
        val pencil = hasContentDescription(text(Res.string.backing_section_edit, CHORUS)) and hasClickAction()
        onAllNodes(pencil)[0].performScrollTo()
        onAllNodes(pencil)[0].performTouchInput { click() }
        tap(hasText(string(Res.string.backing_show_in_song)) and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(saveButton() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        pressBack()
        save()
        assertFalse(ChordProGridSections.sectionsOf(songFile().readText()).single { it.label == CHORUS }.isHidden, songFile().readText())
    }

    @Test
    fun `Undo waits for the open part’s sheet to close so the sheet never shows bars the draft no longer holds`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        openSong()
        openEditBacking()
        openPart(CHORUS)
        val ownBars = hasText(string(Res.string.backing_add)) and hasClickAction() and inSheet
        onNode(ownBars).performScrollTo()
        tap(ownBars)
        // The new bars are named first, the part's own name offered.
        tap(hasText(string(Res.string.done)) and hasClickAction() and inSheet)
        // The section's own name is a selected chip of the sheet too, so the choice is the one its chords match.
        val sungOverOwnBars = hasText(CHORUS) and hasText(string(Res.string.backing_sung_matching)) and isSelected() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(sungOverOwnBars).fetchSemanticsNodes().isNotEmpty() }

        // The key reaches the sheet and the screen under it alike, as a keyboard's would whichever holds the focus.
        onAllNodes(isRoot()).fetchSemanticsNodes().indices.forEach { root ->
            onAllNodes(isRoot())[root].performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        }
        waitForIdle()
        onNode(sungOverOwnBars).assertExists("Undo under the sheet left it showing bars the draft may not hold.")
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertTrue(onAllNodes(hasText(string(Res.string.backing_hidden_note))).fetchSemanticsNodes().isNotEmpty(), "The added bars are not on the chart.")

        // With the sheet closed, Undo takes the bars away, and the part's sheet opened again says so.
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_hidden_note))).fetchSemanticsNodes().isEmpty() }
        openPart(CHORUS)
        onNode(hasText(string(Res.string.backing_no_backing)) and isSelected() and inSheet).assertExists("The part is still sung over the bars Undo took away.")
        onNode(hasText(CHORUS) and hasText(string(Res.string.backing_sung_matching)) and isSelected() and inSheet).assertDoesNotExist()
    }

    @Test
    fun `a part’s sheet offers its times but no style, its head’s style chip being the way in`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.replace("{artist: Campfire Tests}\n", "{artist: Campfire Tests}\n$PAD_STYLE").encodeToByteArray()),
    ) {
        openSong()
        openEditBacking()
        openPart(CHORUS)
        // The last of the two: the first is the kind chip naming the part an intro.
        val sungOverIntro = hasText(INTRO) and hasClickAction() and inSheet
        onAllNodes(sungOverIntro).onLast().performScrollTo()
        onAllNodes(sungOverIntro).onLast().performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_section_times)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        assertTrue(onAllNodes(hasText(string(Res.string.backing_bars_style)) and inSheet).fetchSemanticsNodes().isEmpty(), "The part's sheet offered a style.")
    }

    @Test
    fun `a part head’s Add backing takes the one grid its chords match, and offers the similar ones where none does`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.replace("[Am]Hold on to the [F]ember", "[G]Hold on [C]to the [G]em[D]ber").encodeToByteArray()),
    ) {
        openSong()
        openEditBacking()
        val headChip = hasText(string(Res.string.backing_add)) and hasClickAction() and !inSheet
        onAllNodes(headChip).onFirst().performScrollTo()
        onAllNodes(headChip).onFirst().performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(saveButton() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        // The chorus's G C G D is one chord off the intro played twice, so its chip asks rather than taking it.
        onAllNodes(headChip).onLast().performScrollTo()
        onAllNodes(headChip).onLast().performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasText(string(Res.string.backing_offer_similar)) and hasAnyAncestor(isPopup())).fetchSemanticsNodes().isNotEmpty()
        }
        pressBack()
        save()
        val saved = songFile().readText()
        assertEquals(listOf(0, null, null, null), ChordProSungSections.sectionsOf(saved).map { it.grid }, saved)
    }

    @Test
    fun `the opening part’s time signature picked in its sheet is the song’s`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openSong()
        openEditBacking()
        val pencil = hasContentDescription(text(Res.string.backing_section_edit, INTRO)) and hasClickAction() and !inSheet
        onAllNodes(pencil).onFirst().performScrollTo()
        onAllNodes(pencil).onFirst().performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText("4/4") and hasClickAction() and inSheet).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText("4/4") and hasClickAction() and inSheet)
        tap(hasText("3/4") and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(saveButton() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        pressBack()
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        save()
        val saved = songFile().readText()
        assertTrue("{time: 3/4}" in saved, saved)
        assertTrue(ChordProSectionTimings.timingsOf(saved).none { it.hasOwnTime }, "The intro got a meter of its own: $saved")
    }

    @Test
    fun `Add backing offers the bars a part matches without new bars and those it comes close to beside new bars`() = runAppTest(
        libraryFiles = mapOf(OFFERED_PATH to OFFERED_SONG.encodeToByteArray()),
    ) {
        tap(hasText(OFFERED_TITLE) and hasClickAction())
        waitForIdle()
        openEditBacking()
        val matching = hasText(string(Res.string.backing_sung_matching)) and !inSheet
        val similar = hasText(pluralString(Res.plurals.backing_sung_similar, 1)) and !inSheet
        val newBars = hasText(string(Res.string.backing_new_bars))

        // Two grids holding the verse's chords: both offered as matching, and no new bars, which would play one of them.
        openAddBacking(VERSE)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matching).fetchSemanticsNodes().size == 2 }
        onNode(newBars).assertDoesNotExist()
        tap(hasText(text(Res.string.backing_play_over, OUTRO)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(saveButton() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        save(OFFERED_PATH)
        val taken = File(library, OFFERED_PATH).readText()
        val outro = ChordProGridSections.sectionsOf(taken).single { it.label == OUTRO }.environment
        assertEquals(outro, ChordProSungSections.sectionsOf(taken).single { it.label == VERSE }.grid, taken)

        // A chord off from both: each offered with how many differ, and new bars of the part's own chords beside them.
        openAddBacking(BRIDGE)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(similar).fetchSemanticsNodes().size == 2 }
        tap(newBars and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(saveButton() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        save(OFFERED_PATH)
        val written = File(library, OFFERED_PATH).readText()
        val grids = ChordProGridSections.sectionsOf(written)
        assertEquals(3, grids.size, written)
        val bridgeGrid = ChordProSungSections.sectionsOf(written).single { it.label == BRIDGE }.grid
        assertTrue(bridgeGrid != null && bridgeGrid !in grids.filter { it.label in setOf(INTRO, OUTRO) }.map { it.environment }, written)
    }

    /** Opens the Add backing dropdown on the head of the part named [title]. */
    private fun AppTestScope.openAddBacking(title: String) {
        val chip = hasContentDescription(text(Res.string.backing_add_to, title)) and hasClickAction() and !inSheet
        onNode(chip).performScrollTo()
        tap(chip)
    }

    /** Opens the sheet of the lyric part named [title] on the chart, by its pencil. */
    private fun AppTestScope.openPart(title: String) {
        // A grid of the part's own bars is named as it is and drawn before it, so the part's is the last.
        val pencil = hasContentDescription(text(Res.string.backing_section_edit, title)) and hasClickAction() and !inSheet
        onAllNodes(pencil).onLast().performScrollTo()
        onAllNodes(pencil).onLast().performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_add)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.openSong() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
    }

    private fun AppTestScope.openEditBacking() {
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_add_section))).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Saves the working text and waits for the song's file to hold it. */
    private fun AppTestScope.save(path: String = SONG_PATH) {
        val before = File(library, path).readText()
        tap(saveButton())
        waitForLibrary { File(library, path).readText() != before }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(saveButton() and isEnabled()).fetchSemanticsNodes().isEmpty() }
    }

    /** How many times the chorus's name is drawn: its heading, and a grid of that name the song shows. */
    private fun AppTestScope.labelCount() = onAllNodes(hasText(CHORUS)).fetchSemanticsNodes().size

    private fun AppTestScope.saveButton() = hasContentDescription(string(Res.string.save)) and hasClickAction() and !inSheet

    private fun AppTestScope.songFile() = File(library, SONG_PATH)

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire sung parts test"
        const val SONG_PATH = "songs/campfire_tests-editor_backing_sung.cho"
        const val CHORUS = "Ember chorus"
        const val INTRO = "Intro"
        const val OPENING = "Opening"
        const val PAD = "Pad"
        const val PAD_STYLE = "{x_campfire_start_of_style: label=\"$PAD\"}\n{x_campfire_track: pad: ~}\n{x_campfire_end_of_style}\n"
        const val VERSES = 3
        const val OFFERED_TITLE = "Campfire offered bars test"
        const val OFFERED_PATH = "songs/campfire_tests-editor_backing_offered.cho"
        const val OUTRO = "Outro"
        const val VERSE = "Paper verse"
        const val BRIDGE = "Ember bridge"
        const val FOUR_BARS = "| G . . . | C . . . | D . . . | Em . . . |"
        val OFFERED_SONG = """
            {title: $OFFERED_TITLE}
            {artist: Campfire Tests}

            {start_of_grid: label="$INTRO"}
            $FOUR_BARS
            {end_of_grid}

            {start_of_verse: $VERSE}
            [G]Paper boat [C]on the [D]river [Em]sailing
            {end_of_verse}

            {start_of_bridge: $BRIDGE}
            [G]Ember glow [C]on the [D]water [Am]fading
            {end_of_bridge}

            {start_of_grid: label="$OUTRO"}
            $FOUR_BARS
            {end_of_grid}

        """.trimIndent()
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_grid: label="$INTRO"}
            | G . . . | C . . . |
            {end_of_grid}

        """.trimIndent() + "\n" + (1..VERSES).joinToString("") { verse ->
            "{start_of_verse}\n[G]Paper boat $verse on the [C]river\n{end_of_verse}\n\n"
        } + "{start_of_chorus: $CHORUS}\n[Am]Hold on to the [F]ember\n{end_of_chorus}\n"
    }
}
