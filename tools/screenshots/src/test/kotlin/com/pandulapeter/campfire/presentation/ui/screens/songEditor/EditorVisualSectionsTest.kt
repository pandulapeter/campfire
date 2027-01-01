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

import com.pandulapeter.campfire.presentation.resources.visual_add
import com.pandulapeter.campfire.presentation.resources.setlists_move_down
import com.pandulapeter.campfire.presentation.resources.duplicate
import com.pandulapeter.campfire.presentation.resources.backing_section_untitled
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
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
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import com.pandulapeter.campfire.chordpro.grid.ChordProSectionTimings
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_chart
import com.pandulapeter.campfire.presentation.resources.backing_chords_longer
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_chorus_recall
import com.pandulapeter.campfire.presentation.resources.song_editor_section_bridge
import com.pandulapeter.campfire.presentation.resources.song_editor_section_chorus
import com.pandulapeter.campfire.presentation.resources.song_editor_section_intro
import com.pandulapeter.campfire.presentation.resources.song_editor_section_tab
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.resources.visual_bars
import com.pandulapeter.campfire.presentation.resources.visual_add_section_below
import com.pandulapeter.campfire.presentation.resources.visual_merge_above
import com.pandulapeter.campfire.presentation.resources.visual_section
import com.pandulapeter.campfire.presentation.resources.visual_section_make_repeat
import com.pandulapeter.campfire.presentation.resources.visual_part_repeated
import com.pandulapeter.campfire.presentation.resources.visual_section_repeat
import com.pandulapeter.campfire.presentation.resources.visual_use_chords_of
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.flashesSeenAt
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import androidx.compose.ui.geometry.Offset

/**
 * Lyric sections made on the editor's Visual pane: Add section at the song's end and Add section below on a part's sheet
 * each add one of the kind picked, typed into at once; a part merged into the one above it, its sheet showing it as it
 * slides out; a grid's own time signature, which its sheet offers here and not on the Backing screen; and a part given
 * the chords of another, word by word.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualSectionsTest {

    private val inSheet = hasAnyAncestor(isDialog())
    private val inMenu = hasAnyAncestor(isPopup())

    @Test
    fun `the Chart heading stands over the song only once it holds a grid`() = runSectionsTest {
        val chart = hasText(string(Res.string.backing_chart)) and !inSheet
        assertEquals(0, onAllNodes(chart).fetchSemanticsNodes().size, "The Chart heading stood over a song of words alone.")
        // The song end's line, the same as over every part.
        onAllNodes(hasContentDescription(string(Res.string.visual_add_here)) and hasClickAction() and !inSheet and !inMenu).onLast().performScrollTo().performClick()
        waitForIdle()
        tap(hasText(string(Res.string.visual_bars)) and hasClickAction() and inMenu)
        tap(hasText(string(Res.string.song_editor_section_bridge)) and hasClickAction() and inMenu)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(chart).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `the line after the last part adds a chorus at the song’s end which is typed into at once`() = runSectionsTest {
        onAllNodes(hasContentDescription(string(Res.string.visual_add_here)) and hasClickAction() and !inSheet and !inMenu).onLast().performScrollTo().performClick()
        waitForIdle()
        tap(hasText(string(Res.string.visual_section)) and hasClickAction() and inMenu)
        tap(hasText(string(Res.string.song_editor_section_chorus)) and hasClickAction() and inMenu)
        typeAndLeave("Chorus words")
        save()
        assertEquals(listOf("verse", "verse", "chorus"), environmentsOf(songFile().readText()))
        assertEquals("Chorus words", ChordProSongBlocks.blocksOf(songFile().readText())[2].lines.single().lyrics?.text)
    }

    @Test
    fun `Add section below puts a part between two others which is typed into once the sheet has closed`() = runSectionsTest {
        openSheetOf(FIRST)
        tap(hasText(string(Res.string.visual_add_section_below)) and hasClickAction() and inSheet)
        tap(hasText(string(Res.string.song_editor_section_bridge)) and hasClickAction() and inMenu)
        typeAndLeave("Bridge words")
        save()
        assertEquals(listOf("verse", "bridge", "verse"), environmentsOf(songFile().readText()))
    }

    @Test
    fun `a grid’s and a part’s names typed at the top of their sheets land in the file with the part still played over the grid`() =
        runSectionsTest(PLAYED_OVER) {
            val gridPencil = hasContentDescription(text(Res.string.backing_section_edit, GRID)) and hasClickAction() and !inSheet
            onNode(gridPencil).performScrollTo().performTouchInput { click() }
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and hasText(GRID) and inSheet).fetchSemanticsNodes().isNotEmpty() }
            onNode(hasSetTextAction() and hasText(GRID) and inSheet).performTextReplacement(RENAMED_GRID)
            closeSheet()
            openSheetOf(FIRST)
            onNode(hasSetTextAction() and hasText(FIRST) and inSheet).performTextReplacement(RENAMED_PART)
            closeSheet()
            save()
            val text = songFile().readText()
            assertEquals(listOf(RENAMED_GRID, RENAMED_PART), ChordProSongBlocks.blocksOf(text).map { it.label }, text)
            assertTrue("{x_campfire_over: $RENAMED_GRID}" in text, text)
        }

    @Test
    fun `a grid’s sheet offers a time signature of its own which lands before it alone`() = runSectionsTest(TWO_GRIDS) {
        val pencil = hasContentDescription(text(Res.string.backing_section_edit, SECOND)) and hasClickAction() and !inSheet
        onNode(pencil).performScrollTo().performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText("4/4") and hasClickAction() and inSheet).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText("4/4") and hasClickAction() and inSheet)
        tap(hasText("3/4") and hasClickAction() and inSheet)
        pressBack()
        closeSheet()
        save()
        val text = songFile().readText()
        assertEquals(listOf(null, "3/4"), ChordProSectionTimings.timingsOf(text).map { timing -> timing.time.takeIf { timing.hasOwnTime } }, text)
    }

    @Test
    fun `a grid’s chords made twice as long flash that grid alone once its sheet has closed`() = runSectionsTest(TWO_GRIDS) {
        val pencil = { title: String -> hasContentDescription(text(Res.string.backing_section_edit, title)) and hasClickAction() and !inSheet }
        onNode(pencil(SECOND)).performScrollTo().performTouchInput { click() }
        tap(hasText(string(Res.string.backing_chords_longer)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        // The first grid stands still while the second grows, so only a flash would tint its row.
        val (second, first) = flashesSeenAt(pencil(SECOND), pencil(FIRST))
        assertTrue(second, "The grid did not flash once its sheet had closed.")
        assertTrue(!first, "The grid above it flashed in its place.")
    }

    @Test
    fun `a part merged into the one above it takes its lines`() = runSectionsTest {
        openSheetOf(SECOND)
        tap(hasText(string(Res.string.visual_merge_above)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val (flashed) = flashesSeenAt(pencilOf(FIRST))
        assertTrue(flashed, "The part merged into did not flash once the sheet had closed.")
        save()
        val blocks = ChordProSongBlocks.blocksOf(songFile().readText())
        assertEquals(listOf(FIRST_LINE, SECOND_WORDS), blocks.single().lines.map { it.lyrics?.text?.let { _ -> songFile().readText().lines()[it.line] } })
    }

    @Test
    fun `the sheet of a part merged shows that part while it slides out and never the part after it`() = runSectionsTest(THREE_PARTS) {
        openSheetOf(SECOND)
        assertEquals(0, onAllNodes(hasText(THIRD) and inSheet).fetchSemanticsNodes().size)
        mainClock.autoAdvance = false
        onNode(hasText(string(Res.string.visual_merge_above)) and hasClickAction() and inSheet).performTouchInput { click() }
        repeat(SLIDE_FRAMES) {
            mainClock.advanceTimeByFrame()
            assertEquals(0, onAllNodes(hasText(THIRD) and inSheet).fetchSemanticsNodes().size, "The closing sheet showed the part after the one merged.")
        }
        mainClock.autoAdvance = true
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `a chorus written again is turned into a repeat in one step which no other part offers`() = runSectionsTest(CHORUS_TWICE) {
        val makeRepeat = hasText(string(Res.string.visual_section_make_repeat)) and hasClickAction() and inSheet
        openSheetOf(FIRST)
        assertEquals(0, onAllNodes(makeRepeat).fetchSemanticsNodes().size)
        closeSheet()
        openSheetOf(SECOND)
        onNode(makeRepeat).performScrollTo()
        tap(makeRepeat)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        save()
        assertEquals(CHORUS_TWICE.substringBefore("{start_of_chorus: $SECOND}") + "{chorus: $SECOND}\n", songFile().readText())
    }

    @Test
    fun `Repeat closes the sheet and flashes the repeat it added`() = runSectionsTest(LOWERCASE_CHORUS) {
        openSheetOf("chorus")
        val repeat = hasText(string(Res.string.visual_section_repeat)) and hasClickAction() and inSheet
        onNode(repeat).performScrollTo()
        tap(repeat)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val added = text(Res.string.visual_part_repeated, string(Res.string.song_editor_section_chorus))
        val (flashed) = flashesSeenAt(hasContentDescription(text(Res.string.backing_section_edit, added)) and hasClickAction())
        assertTrue(flashed, "The repeat did not flash once the sheet had closed.")
    }

    @Test
    fun `Duplicate closes the sheet and flashes the copy alone`() = runSectionsTest(UNNAMED_PARTS) {
        val untitled = { number: Int -> string(Res.string.backing_section_untitled, number) }
        openSheetOf(untitled(1))
        val duplicate = hasText(string(Res.string.duplicate)) and hasClickAction() and inSheet
        onNode(duplicate).performScrollTo()
        tap(duplicate)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val (copy, original) = flashesSeenAt(pencilOf(untitled(2)), pencilOf(untitled(1)))
        assertTrue(copy, "The copy did not flash once the sheet had closed.")
        assertTrue(!original, "The part copied flashed in its copy's place.")
        save()
        assertEquals(3, ChordProSongBlocks.blocksOf(songFile().readText()).size)
    }

    @Test
    fun `Duplicate pressed again as the sheet slides out makes no second copy`() = runSectionsTest {
        openSheetOf(SECOND)
        val duplicate = hasText(string(Res.string.duplicate)) and hasClickAction() and inSheet
        onNode(duplicate).performScrollTo()
        mainClock.autoAdvance = false
        repeat(2) {
            onNode(duplicate).performSemanticsAction(SemanticsActions.OnClick)
            mainClock.advanceTimeByFrame()
        }
        mainClock.autoAdvance = true
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        save()
        assertEquals(3, ChordProSongBlocks.blocksOf(songFile().readText()).size)
    }

    @Test
    fun `bars added from a part’s sheet flash once it has closed`() = runSectionsTest {
        openSheetOf(FIRST)
        tap(hasText(string(Res.string.visual_add)) and hasClickAction() and inSheet)
        tap(hasText(string(Res.string.visual_bars)) and hasClickAction() and inMenu)
        tap(hasText(string(Res.string.song_editor_section_bridge)) and hasClickAction() and inMenu)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val (flashed) = flashesSeenAt(pencilOf(string(Res.string.song_editor_section_bridge)))
        assertTrue(flashed, "The bars added did not flash once the sheet had closed.")
    }

    @Test
    fun `a section added from a part’s sheet flashes once it has closed`() = runSectionsTest {
        openSheetOf(FIRST)
        tap(hasText(string(Res.string.visual_add_section_below)) and hasClickAction() and inSheet)
        tap(hasText(string(Res.string.song_editor_section_bridge)) and hasClickAction() and inMenu)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val (added) = flashesSeenAt(pencilOf(string(Res.string.song_editor_section_bridge)))
        assertTrue(added, "The section added did not flash once the sheet had closed.")
    }

    @Test
    fun `a section added between two parts flashes alone as it is typed into`() = runSectionsTest {
        openGapAdd(1)
        tap(hasText(string(Res.string.visual_section)) and hasClickAction() and inMenu)
        pressHoldingClock(hasText(string(Res.string.song_editor_section_bridge)) and hasClickAction() and inMenu)
        val (added, above) = flashesSeenAt(pencilOf(string(Res.string.song_editor_section_bridge)), pencilOf(FIRST))
        assertTrue(added, "The section added did not flash.")
        assertTrue(!above, "The part above it flashed in its place.")
        assertEquals(1, onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().size)
    }

    @Test
    fun `bars added between two parts flash`() = runSectionsTest {
        openGapAdd(1)
        tap(hasText(string(Res.string.visual_bars)) and hasClickAction() and inMenu)
        pressHoldingClock(hasText(string(Res.string.song_editor_section_bridge)) and hasClickAction() and inMenu)
        val (added, above) = flashesSeenAt(pencilOf(string(Res.string.song_editor_section_bridge)), pencilOf(FIRST))
        assertTrue(added, "The bars added did not flash.")
        assertTrue(!above, "The part above them flashed in their place.")
    }

    @Test
    fun `a chorus repeated at the song’s end flashes`() = runSectionsTest(LOWERCASE_CHORUS) {
        openGapAdd(1)
        tap(hasText(string(Res.string.visual_section)) and hasClickAction() and inMenu)
        pressHoldingClock(hasText(string(Res.string.song_editor_insert_chorus_recall)) and hasClickAction() and inMenu)
        val (added) = flashesSeenAt(pencilOf(text(Res.string.visual_part_repeated, string(Res.string.song_editor_section_chorus))))
        assertTrue(added, "The repeat added did not flash.")
    }

    @Test
    fun `a part moved keeps its sheet and flashes where it stands once that is closed`() = runSectionsTest {
        openSheetOf(FIRST)
        tap(hasText(string(Res.string.setlists_move_down)) and hasClickAction() and inSheet)
        closeSheet()
        val (moved, passed) = flashesSeenAt(pencilOf(FIRST), pencilOf(SECOND))
        assertTrue(moved, "The part moved did not flash once its sheet had closed.")
        assertTrue(!passed, "The part it passed flashed in its place.")
    }

    @Test
    fun `the chip of the kind a part already is clears a label that only spells it`() = runSectionsTest(LOWERCASE_CHORUS) {
        openSheetOf("chorus")
        tap(hasText(string(Res.string.song_editor_section_chorus)) and hasClickAction() and inSheet)
        closeSheet()
        save()
        assertTrue("\n{start_of_chorus}\n" in songFile().readText(), songFile().readText())
    }

    @Test
    fun `a right click on a part’s name opens its sheet`() = runSectionsTest {
        onNode(hasText(SECOND) and !inSheet).performMouseInput { rightClick(Offset(height / 2f, height / 2f)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and hasText(SECOND) and inSheet).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `a tab given a kind is headed by it`() = runSectionsTest(TAB_FIRST) {
        openSheetOf(string(Res.string.song_editor_section_tab))
        tap(hasText(string(Res.string.song_editor_section_intro)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasContentDescription(text(Res.string.backing_section_edit, string(Res.string.song_editor_section_intro)))).fetchSemanticsNodes().isNotEmpty()
        }
        closeSheet()
        save()
        assertEquals(listOf("intro", "verse"), environmentsOf(songFile().readText()))
    }

    @Test
    fun `a part given another’s chords has them word by word`() = runSectionsTest {
        openSheetOf(SECOND)
        tap(hasText(string(Res.string.visual_use_chords_of)) and hasClickAction() and inSheet)
        tap(hasText(FIRST) and hasClickAction() and inMenu)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val (given, source) = flashesSeenAt(pencilOf(SECOND), pencilOf(FIRST))
        assertTrue(given, "The part given chords did not flash once the sheet had closed.")
        assertTrue(!source, "The part the chords are of flashed in its place.")
        save()
        assertEquals("[G]Fire [C]light", songFile().readText().lines().first { "light" in it })
    }

    /** Opens Add on the hairline at [index] among those over the parts and after the last. */
    private fun AppTestScope.openGapAdd(index: Int) {
        onAllNodes(hasContentDescription(string(Res.string.visual_add_here)) and hasClickAction() and !inSheet and !inMenu)[index].performScrollTo().performClick()
        waitForIdle()
    }

    /** Presses [entry] of an open menu, the clock then stopped once the menu has gone, before what it added has stopped flashing. */
    private fun AppTestScope.pressHoldingClock(entry: SemanticsMatcher) {
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(entry).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        mainClock.autoAdvance = false
        onNode(entry).performClick()
        mainClock.advanceTimeUntil(TIMEOUT_MILLIS) { onAllNodes(inMenu).fetchSemanticsNodes().isEmpty() }
    }

    /** Types [words] into the line being typed into, then ends the typing. */
    private fun AppTestScope.typeAndLeave(words: String) {
        typedLine().performTextInput(words)
        typedLine().performKeyInput { pressKey(Key.Escape) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isEmpty() }
    }

    private val typedField = hasSetTextAction() and isFocused() and !inSheet

    private fun AppTestScope.typedLine(): SemanticsNodeInteraction {
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isNotEmpty() }
        return onNode(typedField)
    }

    private fun AppTestScope.pencilOf(title: String) = hasContentDescription(text(Res.string.backing_section_edit, title)) and hasClickAction() and !inSheet

    /** Opens the sheet of the part titled [title], by its pencil. */
    private fun AppTestScope.openSheetOf(title: String) {
        val pencil = pencilOf(title)
        onNode(pencil).performScrollTo()
        onNode(pencil).performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.visual_add_section_below)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.closeSheet() {
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
    }

    private fun AppTestScope.save() {
        val before = songFile().readText()
        tap(hasContentDescription(string(Res.string.save)) and hasClickAction() and isEnabled() and !inSheet)
        waitForLibrary { songFile().readText() != before }
    }

    private fun AppTestScope.songFile() = File(library, SONG_PATH)

    private fun environmentsOf(text: String) = ChordProSongBlocks.blocksOf(text).map { it.environment }

    private fun runSectionsTest(song: String = SONG, block: AppTestScope.() -> Unit) = runAppTest(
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
        const val TITLE = "Campfire visual sections test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_sections.cho"
        const val FIRST = "First"
        const val SECOND = "Second"
        const val FIRST_LINE = "[G]Paper [C]boat"
        const val SECOND_WORDS = "Fire light"
        val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n" +
            "{start_of_verse: label=\"$FIRST\"}\n$FIRST_LINE\n{end_of_verse}\n\n" +
            "{start_of_verse: label=\"$SECOND\"}\n$SECOND_WORDS\n{end_of_verse}\n"
        val UNNAMED_PARTS = "{title: $TITLE}\n{artist: Campfire Tests}\n\n$FIRST_LINE\n\n$SECOND_WORDS\n"
        const val THIRD = "Third"
        const val GRID = "Riff"
        const val RENAMED_GRID = "Groundwork"
        const val RENAMED_PART = "Opening"
        val PLAYED_OVER = "{title: $TITLE}\n{artist: Campfire Tests}\n\n" +
            "{start_of_grid: label=\"$GRID\"}\n| G . . . | C . . . |\n{end_of_grid}\n\n" +
            "{start_of_verse: label=\"$FIRST\"}\n{x_campfire_over: $GRID}\n$FIRST_LINE\n{end_of_verse}\n"

        /** More frames than a sheet takes to slide out. */
        const val SLIDE_FRAMES = 60
        val TWO_GRIDS = "{title: $TITLE}\n{artist: Campfire Tests}\n{time: 4/4}\n\n" +
            "{start_of_grid: label=\"$FIRST\"}\n| G . . . | C . . . |\n{end_of_grid}\n\n" +
            "{start_of_grid: label=\"$SECOND\"}\n| D . . . | G . . . |\n{end_of_grid}\n"
        val TAB_FIRST = "{title: $TITLE}\n{artist: Campfire Tests}\n\n" +
            "{start_of_tab}\ne|-0-2-3-2-|\nB|-0-0-0-0-|\nG|---------|\nD|---------|\nA|---------|\nE|---------|\n{end_of_tab}\n\n" +
            "{start_of_verse: label=\"$FIRST\"}\n$FIRST_LINE\n{end_of_verse}\n"
        val CHORUS_TWICE = "{title: $TITLE}\n{artist: Campfire Tests}\n\n" +
            "{start_of_chorus: $FIRST}\n$FIRST_LINE\n{end_of_chorus}\n\n{start_of_chorus: $SECOND}\n$FIRST_LINE\n{end_of_chorus}\n"
        val LOWERCASE_CHORUS = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_chorus: chorus}\n$FIRST_LINE\n{end_of_chorus}\n"
        val THREE_PARTS = "$SONG\n{start_of_verse: label=\"$THIRD\"}\nEmbers\n{end_of_verse}\n"
    }
}
