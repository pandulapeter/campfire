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
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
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
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_editor_format_italic
import com.pandulapeter.campfire.presentation.resources.instrument_banjo
import com.pandulapeter.campfire.presentation.resources.instrument_bass
import com.pandulapeter.campfire.presentation.resources.instrument_guitar
import com.pandulapeter.campfire.presentation.resources.instrument_mandolin
import com.pandulapeter.campfire.presentation.resources.instrument_ukulele
import com.pandulapeter.campfire.presentation.resources.backing_add_section
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_section_untitled
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.setlists_move_up
import com.pandulapeter.campfire.presentation.resources.song_editor_section_chorus
import com.pandulapeter.campfire.presentation.resources.song_editor_section_verse
import com.pandulapeter.campfire.presentation.resources.song_editor_section_abc
import com.pandulapeter.campfire.presentation.resources.song_editor_section_tab
import com.pandulapeter.campfire.presentation.resources.song_file_remove
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add
import com.pandulapeter.campfire.presentation.resources.visual_content_other
import com.pandulapeter.campfire.presentation.resources.visual_content_tab_for
import com.pandulapeter.campfire.presentation.resources.visual_content_tune_for
import com.pandulapeter.campfire.presentation.resources.visual_edit_on_text
import com.pandulapeter.campfire.presentation.resources.visual_note
import com.pandulapeter.campfire.presentation.resources.visual_note_boxed
import com.pandulapeter.campfire.presentation.resources.visual_part_repeated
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
 * What a song holds besides its lines, on the editor's Visual pane: a comment drawn where it stands, changed or taken
 * out through its sheet, and added under a line typed into (Note); a tab and sheet music drawn under a row whose Edit on
 * Text takes the caret to them on the Text pane, of tabs for several instruments only the reader's; a recall and an unnamed paragraph titled as what they are.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualContentsTest {

    private val inSheet = hasAnyAncestor(isDialog())
    private val inMenu = hasAnyAncestor(isPopup())

    @Test
    fun `a comment is drawn and its words and look are changed through its sheet`() = runContentsTest {
        tap(hasText(COMMENT) and hasClickAction() and !inSheet)
        val field = hasSetTextAction() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(field).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText(string(Res.string.visual_note_boxed)) and hasClickAction() and inSheet)
        onNode(field).performTextClearance()
        onNode(field).performTextInput("Loudly")
        tap(hasText(string(Res.string.save)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        save()
        assertTrue("{cb: Loudly}" in songFile().readText(), songFile().readText())
    }

    @Test
    fun `a note under the header and one between two parts are drawn and changed in place`() = runContentsTest(LEAD_SONG) {
        tap(hasText("Capo 2") and hasClickAction() and !inSheet)
        val field = hasSetTextAction() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(field).fetchSemanticsNodes().isNotEmpty() }
        onNode(field).performTextClearance()
        onNode(field).performTextInput("Capo 3")
        tap(hasText(string(Res.string.save)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertTrue(onAllNodes(hasText("Let it ring") and hasClickAction() and !inSheet).fetchSemanticsNodes().isNotEmpty(), "The note between two parts was not drawn.")
        save()
        assertTrue("{comment: Capo 3}\n" in songFile().readText(), songFile().readText())
    }

    @Test
    fun `lines the pane has no drawing for are shown as written with a text block’s prose and a missing picture drawn`() = runContentsTest(WRITTEN_SONG) {
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText("# arranged by a friend")).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(onAllNodes(hasText("{new_page}")).fetchSemanticsNodes().isNotEmpty(), "A directive with no drawing was not shown as written.")
        assertTrue(onAllNodes(hasText("A quiet word before the song", substring = true)).fetchSemanticsNodes().isNotEmpty(), "The text block's prose was not drawn.")
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText("lost-photo.jpg", substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `a comment is removed from its sheet`() = runContentsTest {
        tap(hasText(COMMENT) and hasClickAction() and !inSheet)
        tap(hasContentDescription(string(Res.string.song_file_remove)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        save()
        assertTrue(COMMENT !in songFile().readText(), songFile().readText())
    }

    @Test
    fun `Note under a line typed into adds a comment in the look picked after it`() = runContentsTest {
        onNode(hasContentDescription(VERSE_LINE)).performTouchInput { click(Offset(CHORD_INSET, height - CHORD_INSET)) }
        typedLine()
        tap(hasText(string(Res.string.visual_note)) and hasClickAction() and !inSheet and !inMenu)
        val field = hasSetTextAction() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(field).fetchSemanticsNodes().isNotEmpty() }
        onNode(field).performTextInput("Slowly")
        tap(hasText(string(Res.string.song_editor_format_italic)) and hasClickAction() and inSheet)
        tap(hasText(string(Res.string.save)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        save()
        assertTrue("$VERSE_LINE\n{comment_italic: Slowly}\n" in songFile().readText(), songFile().readText())
    }

    @Test
    fun `Add at the song’s end writes a note after the last part then a tab after it`() = runContentsTest(LEAD_SONG) {
        val add = hasText(string(Res.string.visual_add)) and hasClickAction() and !inMenu
        tap(add)
        tap(hasText(string(Res.string.visual_note)) and inMenu)
        val field = hasSetTextAction() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(field).fetchSemanticsNodes().isNotEmpty() }
        onNode(field).performTextInput("Fade out")
        tap(hasText(string(Res.string.save)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        tap(add)
        tap(hasText(string(Res.string.song_editor_section_tab)) and inMenu)
        save()
        val written = songFile().readText()
        assertTrue(Regex("\\{end_of_chorus\\}\n\n\\{comment: Fade out\\}\n\n\\{start_of_tab\\}\ne\\|-+\\|\n").containsMatchIn(written), written)
        assertTrue(written.trimEnd().endsWith("{end_of_tab}"), written)
    }

    @Test
    fun `Add in a part’s sheet writes sheet music right after the part`() = runContentsTest(LEAD_SONG) {
        tap(hasContentDescription(text(Res.string.backing_section_edit, string(Res.string.song_editor_section_verse))) and hasClickAction())
        tap(hasText(string(Res.string.visual_add)) and hasClickAction() and inSheet)
        tap(hasText(string(Res.string.song_editor_section_abc)) and inMenu)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        save()
        assertTrue("{end_of_verse}\n\n{start_of_abc}\nX:1\n" in songFile().readText(), songFile().readText())
        assertTrue("{end_of_abc}\n\n{comment_italic: Let it ring}\n" in songFile().readText(), songFile().readText())
    }

    @Test
    fun `a note moved up twice from its sheet walks into the part above and past its line`() = runContentsTest(LEAD_SONG) {
        tap(hasText("Let it ring") and hasClickAction() and !inSheet)
        val up = hasText(string(Res.string.setlists_move_up)) and hasClickAction() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(up).fetchSemanticsNodes().isNotEmpty() }
        tap(up)
        tap(up)
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        save()
        assertTrue("{start_of_verse}\n{comment_italic: Let it ring}\n$VERSE_LINE\n{end_of_verse}\n\n{start_of_chorus}" in songFile().readText(), songFile().readText())
    }

    @Test
    fun `a tab and a tune are drawn under rows whose Edit on Text puts the caret at them on the Text pane`() = runContentsTest {
        assertDrawn(hasText(string(Res.string.song_editor_section_tab)))
        assertDrawn(hasText(text(Res.string.visual_content_tune_for, TUNE)))
        assertDrawn(hasContentDescription(TAB_LINE))
        // An engraved tune is read as its title and chords; its text, drawn until then, as its ABC lines.
        assertDrawn(SemanticsMatcher("an engraved tune") { node -> node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { it.startsWith(TUNE) } })
        val edit = hasText(string(Res.string.visual_edit_on_text)) and hasClickAction() and !inSheet
        onAllNodes(edit)[0].performScrollTo()
        onAllNodes(edit)[0].performClick()
        val field = hasSetTextAction() and isFocused()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(field).fetchSemanticsNodes().isNotEmpty() }
        val selection = onNode(field).fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange]
        // The tab's run starts at its own start line, which is where the caret lands.
        assertEquals(SONG.indexOf("{start_of_tab}"), selection.start)
    }

    @Test
    fun `tabs written for instruments are each named by theirs`() = runContentsTest(TABS_SONG) {
        listOf(Res.string.instrument_guitar, Res.string.instrument_ukulele, Res.string.instrument_mandolin, Res.string.instrument_banjo, Res.string.instrument_bass).forEach {
            assertDrawn(hasText(string(Res.string.visual_content_tab_for, string(it))))
        }
        // The group is the guitar player's, as on song details: their tab is drawn, the others stay rows.
        assertDrawn(hasContentDescription(INSTRUMENT_TAB_LINE))
        assertEquals(1, onAllNodes(hasContentDescription(INSTRUMENT_TAB_LINE)).fetchSemanticsNodes().size)
    }

    @Test
    fun `a recall and an unnamed paragraph are titled as what they are`() = runContentsTest {
        val chorus = string(Res.string.song_editor_section_chorus)
        assertDrawn(hasContentDescription(text(Res.string.backing_section_edit, text(Res.string.visual_part_repeated, chorus))))
        assertDrawn(hasContentDescription(text(Res.string.backing_section_edit, string(Res.string.backing_section_untitled, 5))))
    }

    @Test
    fun `a verse sung over a hidden grid shows its own sung-over and style lines as no other content`() = runContentsTest(SUNG_SONG) {
        assertDrawn(hasContentDescription(VERSE_LINE))
        assertEquals(0, onAllNodes(hasText(string(Res.string.visual_content_other)) and !inSheet).fetchSemanticsNodes().size)
    }

    private val typedField = hasSetTextAction() and isFocused() and !inSheet

    private fun AppTestScope.typedLine(): SemanticsNodeInteraction {
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isNotEmpty() }
        return onNode(typedField)
    }

    private fun AppTestScope.assertDrawn(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher and !inSheet).fetchSemanticsNodes().isNotEmpty() }

    private fun AppTestScope.save() {
        val before = songFile().readText()
        tap(hasContentDescription(string(Res.string.save)) and hasClickAction() and isEnabled() and !inSheet)
        waitForLibrary { songFile().readText() != before }
    }

    private fun AppTestScope.songFile() = File(library, SONG_PATH)

    private fun runContentsTest(song: String = SONG, block: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to song.encodeToByteArray()),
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
        const val TITLE = "Campfire visual contents test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_contents.cho"
        const val VERSE_LINE = "[G]Paper boat on the river"
        const val COMMENT = "Softly"
        const val TUNE = "Little tune"
        const val TAB_LINE = "e|--0--2--3--|"
        const val INSTRUMENT_TAB_LINE = "G|--0--2--|"
        val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n" +
            "{start_of_verse}\n$VERSE_LINE\n{ci: $COMMENT}\n[C]Drifting down\n{end_of_verse}\n\n" +
            "{start_of_chorus}\n[D]Sing it loud\n{end_of_chorus}\n\n" +
            "{start_of_tab}\n$TAB_LINE\n{end_of_tab}\n\n" +
            "{chorus}\n\n" +
            "Just some words\nwith no section\n\n" +
            "{start_of_abc}\nX:1\nT:$TUNE\nM:4/4\nL:1/4\nK:G\n\"G\"GABc|\"D\"d2B2|\n{end_of_abc}\n"
        val LEAD_SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n{comment: Capo 2}\n\n" +
            "{start_of_verse}\n$VERSE_LINE\n{end_of_verse}\n\n{comment_italic: Let it ring}\n\n{start_of_chorus}\n[D]Sing it loud\n{end_of_chorus}\n"
        val WRITTEN_SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_textblock}\nA quiet word before the song\n{end_of_textblock}\n\n" +
            "{start_of_verse}\n$VERSE_LINE\n# arranged by a friend\n{end_of_verse}\n\n{new_page}\n\n{start_of_chorus}\n[D]Sing it loud\n{image: src=\"lost-photo.jpg\"}\n{end_of_chorus}\n"
        val TABS_SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n" +
            listOf("guitar", "ukulele", "mandolin", "banjo", "bass").joinToString("") { "{start_of_tab-$it: Picking pattern}\n$INSTRUMENT_TAB_LINE\n{end_of_tab}\n\n" }
        val SUNG_SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n" +
            "{start_of_grid: Verse 1}\n{x_campfire_hidden}\n| G . . . | C . . . |\n{end_of_grid}\n\n" +
            "{start_of_verse: Verse 1}\n{x_campfire_over: Verse 1}\n{x_campfire_style: folk}\n$VERSE_LINE\n[C]Drifting down\n{end_of_verse}\n"
    }
}
