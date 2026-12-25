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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.ResolvedTextDirection
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.openEditor
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.textLayout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The editor's field lays its lines out in its song's direction, whatever the interface's, and moves by each line's own. */
@OptIn(ExperimentalTestApi::class)
internal class EditorDirectionTest {

    @Test
    fun `a Hebrew song's lines are laid out from the right in an English interface`() = runAppTest(songs = listOf(SONG_FILE)) {
        tap(hasText(SONG_TITLE) and hasClickAction())
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        val (text, layout) = fieldLayout()
        listOf("{title: Shir Laderech}", "Hey").forEach { line ->
            val index = layout.getLineForOffset(text.indexOf(line))
            assertEquals(ResolvedTextDirection.Rtl, layout.getParagraphDirection(text.indexOf(line)), line)
            assertTrue(layout.getLineLeft(index) > 0f && layout.getLineRight(index) >= layout.size.width - 1f, "$line ends at ${layout.getLineRight(index)} of ${layout.size.width}.")
        }
    }

    @Test
    fun `Left moves back on a directive of a Hebrew song and Shift + Left selects backwards`() = runAppTest(songs = listOf(SONG_FILE)) {
        openHebrewEditor()
        val start = fieldText().indexOf("Laderech")
        selectInField(TextRange(start))
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.DirectionLeft) }
        waitForIdle()
        assertEquals(TextRange(start - 1), fieldSelection())
        onNode(hasSetTextAction()).performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.DirectionLeft) } }
        waitForIdle()
        assertEquals(TextRange(start - 1, start - 2), fieldSelection())
    }

    @Test
    fun `Left moves forward on a Hebrew lyric line of a Hebrew song`() = runAppTest(songs = listOf(SONG_FILE)) {
        openHebrewEditor()
        val start = fieldText().indexOf("[Am]") + "[Am]".length
        selectInField(TextRange(start))
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.DirectionLeft) }
        waitForIdle()
        assertTrue(fieldSelection().end > start, "The caret went to ${fieldSelection()} from $start.")
    }

    @Test
    fun `an English song's lines are laid out from the left in a right-to-left interface`() = runAppTest(
        appearance = TestAppearance(language = AppLanguage.HEBREW),
    ) {
        openEditor()
        val (_, layout) = fieldLayout()
        assertEquals(ResolvedTextDirection.Ltr, layout.getParagraphDirection(0))
        assertEquals(0f, layout.getLineLeft(0))
    }

    @Test
    fun `a Hebrew song retyped in English turns its lines to the left once the typing pauses`() = runAppTest(songs = listOf(SONG_FILE)) {
        openHebrewEditor()
        onNode(hasSetTextAction()).performTextReplacement(ENGLISH_SONG)
        waitUntil { fieldLayout().second.getParagraphDirection(0) == ResolvedTextDirection.Ltr }
        assertEquals(0f, fieldLayout().second.getLineLeft(0))
    }

    @Test
    fun `an English song's comment is laid out from the left on the Visual pane in a right-to-left interface`() = runAppTest(
        appearance = TestAppearance(language = AppLanguage.HEBREW),
        libraryFiles = mapOf("songs/campfire_tests-comment.cho" to "{title: $COMMENT_TITLE}\n\n{comment: $COMMENT}\n[G]Paper boat".encodeToByteArray()),
    ) {
        tap(hasText(COMMENT_TITLE) and hasClickAction())
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText(COMMENT), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(ResolvedTextDirection.Ltr, textLayout(hasText(COMMENT)).getParagraphDirection(0))
        val comment = onNode(hasText(COMMENT), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val line = onNode(hasContentDescription("[G]Paper boat"), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(line.left, comment.left, "The comment does not start where the song's lines do.")
    }

    private fun AppTestScope.openHebrewEditor() {
        tap(hasText(SONG_TITLE) and hasClickAction())
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
    }

    private fun AppTestScope.selectInField(selection: TextRange) {
        onNode(hasSetTextAction()).performTextInputSelection(selection)
        waitForIdle()
    }

    private fun AppTestScope.fieldText() = onNode(hasSetTextAction()).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    private fun AppTestScope.fieldSelection() = onNode(hasSetTextAction()).fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange]

    /** The text of the editor's field and its layout. */
    private fun AppTestScope.fieldLayout(): Pair<String, TextLayoutResult> {
        val config = onNode(hasSetTextAction()).fetchSemanticsNode().config
        val layouts = mutableListOf<TextLayoutResult>()
        val _ = config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return config[SemanticsProperties.EditableText].text to layouts.single()
    }
}

private const val COMMENT = "Softly now."
private const val COMMENT_TITLE = "Campfire comment test"
private const val SONG_FILE = "campfire_tests-shir_laderech.cho"
private const val SONG_TITLE = "Shir Laderech"
private const val ENGLISH_SONG = "{title: Shir Laderech}\n\n[G]Hey, the road is long and the [C]night is young\n"
