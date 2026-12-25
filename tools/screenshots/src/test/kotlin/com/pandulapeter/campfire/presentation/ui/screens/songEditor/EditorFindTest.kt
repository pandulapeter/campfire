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
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_editor_find
import com.pandulapeter.campfire.presentation.resources.song_editor_find_and_replace
import com.pandulapeter.campfire.presentation.resources.song_editor_find_match_count
import com.pandulapeter.campfire.presentation.resources.song_editor_find_no_matches
import com.pandulapeter.campfire.presentation.resources.song_editor_find_previous
import com.pandulapeter.campfire.presentation.resources.song_editor_find_query
import com.pandulapeter.campfire.presentation.resources.song_editor_replace_all
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.APP_LANGUAGES
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.isWhole
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.textLayout
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The editor's Find and Find and replace open on what is selected in the field, also when they are picked from the menu,
 * whose popup takes the focus from the field (which collapses its selection as it loses it) before the entry is picked.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorFindTest {

    @Test
    fun `Find picked from the menu opens on the word selected in the field and Back closes it`() = runAppTest {
        assertMenuEntryOpensOnSelection(Res.string.song_editor_find)
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasAnyAncestor(isDialog())).fetchSemanticsNodes().isEmpty() }
        onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun `Find and replace picked from the menu opens on the word selected in the field`() = runAppTest {
        assertMenuEntryOpensOnSelection(Res.string.song_editor_find_and_replace)
    }

    @Test
    fun `on a desktop the Find and replace keys open it on the word selected in the field`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        assertKeysOpenOnSelection(Key.R)
        onNode(hasText(string(Res.string.song_editor_replace_all)) and hasAnyAncestor(isDialog())).assertExists()
    }

    @Test
    fun `on a desktop the Find keys open it on the word selected in the field, with nothing to replace`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        assertKeysOpenOnSelection(Key.F)
        onNode(hasText(string(Res.string.song_editor_replace_all)) and hasAnyAncestor(isDialog())).assertDoesNotExist()
    }

    @Test
    fun `on a desktop Enter in the query steps to the next match and Shift and Enter back`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        assertKeysOpenOnSelection(Key.F)
        val query = onNode(hasSetTextAction() and hasText(string(Res.string.song_editor_find_query)) and hasAnyAncestor(isDialog()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { matchCount() != null }
        val (first, total) = matchCount()!!
        assertTrue(total > 1, "The song holds $total matches, too few to step through.")
        query.performKeyInput { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { matchCount() == first % total + 1 to total }
        query.performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Enter) } }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { matchCount() == first to total }
    }

    @Test
    fun `a query typed on until nothing matches leaves nothing selected and taking the letter back finds the same match`() = runAppTest {
        openEditorWithSelection()
        val field = onNode(hasSetTextAction() and !hasAnyAncestor(isDialog()))
        fun selection() = field.fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange]
        assertMenuEntryOpensSearch(Res.string.song_editor_find)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { matchCount() != null }
        val match = selection()
        val query = onNode(hasSetTextAction() and hasText(string(Res.string.song_editor_find_query)) and hasAnyAncestor(isDialog()))
        query.performTextReplacement(SELECTED + "x")
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { matchCount() == null && selection() == TextRange(match.min) }
        query.performTextReplacement(SELECTED)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { selection() == match }
    }

    @Test
    fun `the note that nothing matches is whole and leaves the query room in every language at every text size`() = APP_LANGUAGES.forEach { language ->
        listOf(1f, 2f).forEach { textScale ->
            runAppTest(appearance = TestAppearance(language = language, textScale = textScale)) {
                openEditorWithSelection()
                assertMenuEntryOpensSearch(Res.string.song_editor_find)
                onNode(hasSetTextAction() and hasText(string(Res.string.song_editor_find_query)) and hasAnyAncestor(isDialog())).performTextReplacement(SELECTED + "x")
                val note = hasText(string(Res.string.song_editor_find_no_matches))
                waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(note, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
                waitForIdle()
                val layout = textLayout(note)
                val case = "${language.id} at $textScale"
                assertTrue(layout.isWhole && layout.lineCount == 1, "$case: the note is cut short or broken onto ${layout.lineCount} lines.")
                assertTrue(layout.size.width < TestWindow.PHONE.width.value / 2, "$case: the note is ${layout.size.width} wide.")
            }
        }
    }

    @Test
    fun `stepping to the previous match right after the window has become shorter keeps the editor open`() = runAppTest {
        openEditorWithSelection()
        val field = onNode(hasSetTextAction() and !hasAnyAncestor(isDialog()))
        // Read before the sheet opens: the field makes room under its last line for the sheet once that has settled, after
        // a delay in real time, which a busy machine may spend before the next line of this test runs. The window only
        // grows taller, so that the lines wrap as they did and the field is taller for that room alone.
        val height = field.fetchSemanticsNode().size.height
        assertMenuEntryOpensSearch(Res.string.song_editor_find)
        resizeWindow(TALL_WINDOW.width, TALL_WINDOW.height)
        waitForIdle()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { matchCount() != null }
        val (first, total) = matchCount()!!
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { field.fetchSemanticsNode().size.height > height }
        // Stepped by hand, so that the match changes before the search has settled on how much of the shorter pane it leaves.
        mainClock.autoAdvance = false
        resizeWindow(TestWindow.PHONE_ON_ITS_SIDE.width, TestWindow.PHONE_ON_ITS_SIDE.height)
        repeat(3) { mainClock.advanceTimeByFrame() }
        onNode(hasContentDescription(string(Res.string.song_editor_find_previous)) and hasClickAction()).performClick()
        repeat(3) { mainClock.advanceTimeByFrame() }
        mainClock.autoAdvance = true
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { matchCount() == (first - 2).mod(total) + 1 to total }
    }

    /** Which match the search is on and of how many, as its sheet says. */
    private fun AppTestScope.matchCount(): Pair<Int, Int>? {
        val pattern = Regex(string(Res.string.song_editor_find_match_count, 1, 2).split('1', '2').joinToString("(\\d+)") { Regex.escape(it) })
        return onAllNodes(hasAnyAncestor(isDialog()) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes()
            .flatMap { it.config[SemanticsProperties.Text] }
            .firstNotNullOfOrNull { pattern.matchEntire(it.text) }
            ?.let { it.groupValues[1].toInt() to it.groupValues[2].toInt() }
    }

    /** Presses Ctrl and [key] in the field with [SELECTED] selected, and checks the search opens on it. */
    private fun AppTestScope.assertKeysOpenOnSelection(key: Key) {
        openEditor()
        val field = onNode(hasSetTextAction() and !hasAnyAncestor(isDialog()))
        field.performTouchInput { click() }
        waitForIdle()
        val start = field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text.indexOf(SELECTED)
        field.performTextInputSelection(TextRange(start, start + SELECTED.length))
        waitForIdle()
        field.performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(key) } }
        val query = hasSetTextAction() and hasText(string(Res.string.song_editor_find_query)) and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(query).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(SELECTED, onNode(query).fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    }

    /** Picks [entry] from the menu of the editor with [SELECTED] selected in its field, and checks the search opens on it. */
    private fun AppTestScope.assertMenuEntryOpensOnSelection(entry: StringResource) {
        openEditorWithSelection()
        assertMenuEntryOpensSearch(entry)
    }

    private fun AppTestScope.openEditorWithSelection() {
        openEditor()
        val field = onNode(hasSetTextAction() and !hasAnyAncestor(isDialog()))
        field.performTouchInput { click() }
        waitForIdle()
        val start = field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text.indexOf(SELECTED)
        field.performTextInputSelection(TextRange(start, start + SELECTED.length))
        waitForIdle()
    }

    private fun AppTestScope.assertMenuEntryOpensSearch(entry: StringResource) {
        tap(hasContentDescription(string(Res.string.songs_actions)) and hasClickAction() and !hasAnyAncestor(isPopup()))
        tap(hasText(string(entry)) and hasClickAction() and hasAnyAncestor(isPopup()))
        val query = hasSetTextAction() and hasText(string(Res.string.song_editor_find_query)) and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(query).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(SELECTED, onNode(query).fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    }

    /** Opens the house song's editor from Songs, through its details screen's actions. */
    private fun AppTestScope.openEditor() {
        tap(hasText(RISING_SUN_TITLE) and hasClickAction())
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.tap(matcher: SemanticsMatcher) {
        onNode(matcher).performTouchInput { click() }
        waitForIdle()
    }
}

private val TALL_WINDOW = TestWindow(width = TestWindow.PHONE.width, height = 1280.dp)
private const val RISING_SUN_TITLE = "House of the Rising Sun"
private const val SELECTED = "Rising"
private const val TIMEOUT_MILLIS = 10_000L
