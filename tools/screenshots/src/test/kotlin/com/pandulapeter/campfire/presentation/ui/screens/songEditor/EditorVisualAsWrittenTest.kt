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

import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.field_problem_notation
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.setlists_move_up
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.resources.visual_edit_source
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
 * What the editor's Visual pane types as written: a tab's or a tune's lines pressed become a field over them at their
 * place, what is typed reaching the file and the drawing under it, a run of typing one undo step, the notation engine's
 * problems marked; and the Visual / Text toggle keeping the place both ways.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualAsWrittenTest {

    private val inSheet = hasAnyAncestor(isDialog())
    private val typedField = hasSetTextAction() and isFocused() and !inSheet

    @Test
    fun `a fret typed into a tab on Visual is written into the file and drawn on its staff`() = runAsWrittenTest {
        startTyping(TAB_LINE)
        typedField().performTextReplacement(TAB.replace(TAB_LINE, TYPED_TAB_LINE))
        waitUntilRested { onAllNodes(hasContentDescription(TYPED_TAB_LINE) and !inSheet).fetchSemanticsNodes().isNotEmpty() }
        save()
        assertTrue(TAB.replace(TAB_LINE, TYPED_TAB_LINE) in songFile().readText(), songFile().readText())
    }

    @Test
    fun `Move up beside a tab typed as written walks it past the part above whole`() = runAsWrittenTest {
        startTyping(TAB_LINE)
        tap(hasContentDescription(string(Res.string.setlists_move_up)) and hasClickAction() and !inSheet)
        typedField()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.setlists_move_up)) and isNotEnabled() and !inSheet).fetchSemanticsNodes().isNotEmpty() }
        save()
        assertTrue("{artist: Campfire Tests}\n\n$TAB\n\n{start_of_verse}" in songFile().readText(), songFile().readText())
    }

    @Test
    fun `an unreadable line of a tune typed as written is marked with the notation engine’s reason`() = runAsWrittenTest {
        startTyping(TUNE)
        val field = typedField()
        field.performTextReplacement(TUNE_BLOCK.replace(TUNE_NOTES, UNREADABLE_NOTES))
        val decoration = UNREADABLE_NOTES.indexOf("!xyz!") + 2
        val prefix = text(Res.string.field_problem_notation, "xyz").substringBefore("xyz")
        val reason = SemanticsMatcher("the notation engine's reason") { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text.startsWith(prefix) && "xyz" in it.text }
        }
        // The problems are read once typing rests, so the caret is moved into the decoration until they are there to name.
        val offset = TUNE_BLOCK.replace(TUNE_NOTES, UNREADABLE_NOTES).indexOf(UNREADABLE_NOTES) + decoration
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            field.performTextInputSelection(TextRange(0))
            field.performTextInputSelection(TextRange(offset))
            mainClock.advanceTimeBy(TOOLTIP_WAIT_MILLIS)
            waitForIdle()
            onAllNodes(reason).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `an undo takes a run of typing as written back whole`() = runAsWrittenTest {
        startTyping(TAB_LINE)
        val field = typedField()
        field.performTextInputSelection(TextRange(TAB.indexOf(TAB_LINE) + TAB_LINE.length - 1))
        field.performTextInput("1")
        field.performTextInput("2")
        val typed = TAB_LINE.dropLast(1) + "12|"
        waitUntilRested { onAllNodes(hasContentDescription(typed) and !inSheet).fetchSemanticsNodes().isNotEmpty() }
        tap(hasContentDescription(string(Res.string.song_editor_undo)) and hasClickAction() and isEnabled())
        waitUntilRested { onAllNodes(hasContentDescription(TAB_LINE) and !inSheet).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(onAllNodes(hasContentDescription(typed) and !inSheet).fetchSemanticsNodes().isEmpty(), "A single undo left part of the run.")
    }

    @Test
    fun `a tab emptied as written is taken out and typing ends rather than go on in the tune after it`() = runAsWrittenTest {
        startTyping(TAB_LINE)
        typedField().performTextReplacement("")
        waitUntilRested { onAllNodes(typedField).fetchSemanticsNodes().isEmpty() }
        save()
        assertTrue("{end_of_verse}\n\n$TUNE_BLOCK" in songFile().readText(), songFile().readText())
    }

    @Test
    fun `Visual opens on the part holding the caret and Text on the first line of the part at Visual’s top`() = runAsWrittenTest(song = LONG_SONG, isVisual = false) {
        val field = onNode(hasSetTextAction() and !inSheet)
        field.performTextInputSelection(TextRange(LONG_SONG.indexOf(CHORUS_LINE)))
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        tap(hasText(string(Res.string.backing_view_text)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and !inSheet).fetchSemanticsNodes().isNotEmpty() }
        val selection = onNode(hasSetTextAction() and !inSheet).fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange]
        assertEquals(TextRange(LONG_SONG.indexOf("{start_of_chorus}")), selection)
    }

    /** Presses the item whose drawing or lines as written hold [shown], typing it as written. */
    private fun AppTestScope.startTyping(shown: String) {
        val label = string(Res.string.visual_edit_source)
        val item = SemanticsMatcher("an item typed as written holding $shown") { node ->
            node.config.getOrNull(SemanticsActions.OnClick)?.label == label &&
                (node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text })
                    .any { shown in it }
        }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(item).fetchSemanticsNodes().isNotEmpty() }
        onNode(item).performScrollTo()
        tap(item)
        typedField()
    }

    private fun AppTestScope.typedField(): SemanticsNodeInteraction {
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isNotEmpty() }
        return onNode(typedField)
    }

    /** Waits for [condition], the clock moved past the rest typing as written waits before it is drawn again. */
    private fun AppTestScope.waitUntilRested(condition: () -> Boolean) = waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        mainClock.advanceTimeBy(REST_MILLIS)
        waitForIdle()
        condition()
    }

    private fun AppTestScope.save() {
        val before = songFile().readText()
        tap(hasContentDescription(string(Res.string.save)) and hasClickAction() and isEnabled() and !inSheet)
        waitForLibrary { songFile().readText() != before }
    }

    private fun AppTestScope.songFile() = File(library, SONG_PATH)

    private fun runAsWrittenTest(song: String = SONG, isVisual: Boolean = true, block: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to song.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        if (isVisual) {
            tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        } else {
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and !inSheet).fetchSemanticsNodes().isNotEmpty() }
        }
        block()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val REST_MILLIS = 600L
        const val TOOLTIP_WAIT_MILLIS = 1_000L
        const val TITLE = "Campfire as written test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_as_written.cho"
        const val TAB_LINE = "e|--0--2--3--|"
        const val TYPED_TAB_LINE = "e|--0--2--5--|"
        const val TAB = "{start_of_tab}\n$TAB_LINE\n{end_of_tab}"
        const val TUNE = "Little tune"
        const val TUNE_NOTES = "\"G\"GABc|\"D\"d2B2|"
        const val UNREADABLE_NOTES = "\"G\"G !xyz!ABc|\"D\"d2B2|"
        const val TUNE_BLOCK = "{start_of_abc}\nX:1\nT:$TUNE\nM:4/4\nL:1/4\nK:G\n$TUNE_NOTES\n{end_of_abc}"
        const val CHORUS_LINE = "[D]Sing it loud"
        val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n[G]Paper boat on the river\n{end_of_verse}\n\n" +
            "$TAB\n\n$TUNE_BLOCK\n"
        val LONG_SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n" +
            "{start_of_verse}\n" + (1..30).joinToString("") { "[G]Paper boat number $it\n" } + "{end_of_verse}\n\n" +
            "{start_of_chorus}\n$CHORUS_LINE\n{end_of_chorus}\n\n" +
            "{start_of_verse}\n" + (1..30).joinToString("") { "[C]Drifting down number $it\n" } + "{end_of_verse}\n"
    }
}
