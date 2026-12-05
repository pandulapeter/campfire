/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.sheet

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.create
import com.pandulapeter.campfire.presentation.resources.song_editor_discard
import com.pandulapeter.campfire.presentation.resources.song_editor_draft_restored
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_title
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_new_song
import com.pandulapeter.campfire.presentation.resources.songs_search
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.KEYBOARD_HEIGHT
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openEditor
import com.pandulapeter.campfire.screenshots.openNewSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.isWhole
import com.pandulapeter.campfire.screenshots.textLayout
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * One user's way through the search, the editor, and a sheet with the on-screen keyboard raised and lowered between:
 * what is typed survives the keyboard and a restart, and what is being typed or picked stays above it.
 */
@OptIn(ExperimentalTestApi::class)
internal class KeyboardUpFlowTest {

    @Test
    fun `the search, the editor, and a sheet keep what is typed and where it is typed above the keyboard, across a restart`() = keyboardFlow(TestAppearance())

    @Test
    fun `in Hebrew the search, the editor, and a sheet keep what is typed above the keyboard, across a restart`() =
        keyboardFlow(TestAppearance(language = AppLanguage.HEBREW))

    @Test
    fun `at the largest text size the search, the editor, and a sheet keep what is typed above the keyboard, with their buttons whole`() =
        keyboardFlow(TestAppearance(textScale = LARGEST_TEXT_SCALE))

    private fun keyboardFlow(appearance: TestAppearance) = Words.of(appearance).let { words ->
        runAppTest(appearance = appearance, songs = words.songs) {
            tap(hasContentDescription(string(Res.string.songs_search)) and hasClickAction())
            keyboardHeight = KEYBOARD_HEIGHT
            onNode(hasSetTextAction()).performTextInput(words.query)
            val match = hasText(words.title, substring = true) and hasClickAction()
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(match).fetchSemanticsNodes().isNotEmpty() }
            assertInRoom("The search field", onNode(hasSetTextAction()).fetchSemanticsNode().boundsInRoot)
            assertInRoom("The first match", onAllNodes(match).fetchSemanticsNodes().first().boundsInRoot)
            tap(match)
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodesWithContentDescription(string(Res.string.songs_actions)).fetchSemanticsNodes().isNotEmpty() }
            pressBack()
            keyboardHeight = 0.dp
            // The search hides every other song, the one the editor is opened on among them.
            pressBack()
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodesWithText(RISING_SUN_TITLE).fetchSemanticsNodes().isNotEmpty() }

            openEditor()
            focusEditorWithKeyboard()
            val field = onNode(hasSetTextAction())
            field.performTextInputSelection(TextRange(field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text.length))
            field.performTextInput("\n${words.line}")
            awaitLastLineInRoom()
            keyboardHeight = 0.dp
            waitForIdle()
            keyboardHeight = KEYBOARD_HEIGHT
            waitForIdle()
            assertTrue(words.line in editorText(), "The typed line went with the keyboard.")

            restart()
            // The snackbar is a short one, which the restart's own wait may outlast, so it is looked for at once.
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodesWithText(string(Res.string.song_editor_draft_restored)).fetchSemanticsNodes().isNotEmpty() }
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { words.line in editorText() }
            focusEditorWithKeyboard()
            assertTrue(words.line in editorText(), "The restored line went with the keyboard.")
            awaitLastLineInRoom()
            keyboardHeight = 0.dp
            tap(hasContentDescription(string(Res.string.close)))
            assertWhole(appearance, string(Res.string.song_editor_discard))
            tap(hasText(string(Res.string.song_editor_discard)) and hasClickAction() and hasAnyAncestor(isDialog()))
            val newSong = hasContentDescription(string(Res.string.songs_new_song))
            repeat(MAX_BACKS) { if (onAllNodes(newSong).fetchSemanticsNodes().isEmpty()) pressBack() }
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(newSong).fetchSemanticsNodes().isNotEmpty() }

            openNewSong()
            val title = hasText(string(Res.string.song_editor_insert_title)) and hasSetTextAction()
            onNode(title).performTextInput(words.title)
            keyboardHeight = 0.dp
            waitForIdle()
            keyboardHeight = KEYBOARD_HEIGHT
            waitForIdle()
            onNode(title and hasText(words.title)).assertExists()
            assertWhole(appearance, string(Res.string.create))
            assertInRoom("The sheet's Create", onNode(hasText(string(Res.string.create)) and hasClickAction()).fetchSemanticsNode().boundsInRoot)
            pressBack()
        }
    }

    private fun AppTestScope.focusEditorWithKeyboard() {
        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        keyboardHeight = KEYBOARD_HEIGHT
        waitForIdle()
    }

    private fun AppTestScope.editorText() = onAllNodes(hasSetTextAction()).fetchSemanticsNodes().firstOrNull()
        ?.config?.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()

    /**
     * Waits for the editor's last line, the one being typed, to be shown above the keyboard: the field scrolls inside
     * the editor and brings the caret into view, so its line's bottom is the field's top plus the line's in the field (the
     * field's position, not its bounds, which are clipped to what the scroll shows).
     */
    private fun AppTestScope.awaitLastLineInRoom() {
        fun lastLineBottom(): Float {
            val layout = textLayout(hasSetTextAction())
            return onNode(hasSetTextAction()).fetchSemanticsNode().positionInRoot.y + layout.getLineBottom(layout.lineCount - 1)
        }
        try {
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { lastLineBottom() in 0f..ROOM }
        } catch (exception: Throwable) {
            throw AssertionError("The line being typed is not above the keyboard (bottom at ${lastLineBottom()} dp, room for $ROOM dp).", exception)
        }
    }

    /** Checks at a text size past the default that the text of the button labelled [label] is shown whole. */
    private fun AppTestScope.assertWhole(appearance: TestAppearance, label: String) {
        if (appearance.textScale > 1f) assertTrue(textLayout(hasText(label)).isWhole, "The button $label is cut at ${appearance.textScale}×.")
    }

    /** Checks that [bounds] (in dp, since the tests' density is one) is inside the room the keyboard leaves. */
    private fun assertInRoom(what: String, bounds: Rect) =
        assertTrue(bounds.top >= 0f && bounds.bottom <= ROOM, "$what is not above the keyboard ($bounds, room for $ROOM dp).")

    /** What is typed and looked for in [TestAppearance.language]: a song of its own language where there is one. */
    private class Words(val songs: List<String>, val query: String, val title: String, val line: String) {
        companion object {
            fun of(appearance: TestAppearance) = when (appearance.language) {
                AppLanguage.HEBREW -> Words(
                    songs = listOf("campfire_tests-shir_aroch.cho", "campfire_tests-shir_laderech.cho"),
                    // The titles are Latin transliterations and the search reads titles, so the Hebrew is the line typed.
                    query = "Aroch",
                    title = "Shir Aroch",
                    line = "שורה שהוקלדה מעל המקלדת",
                )
                else -> Words(songs = emptyList(), query = "Rising", title = RISING_SUN_TITLE, line = "A line typed above the keyboard")
            }
        }
    }
}

/** The room a phone's keyboard leaves above it, in dp. */
private val ROOM = TestWindow.PHONE.height.value - KEYBOARD_HEIGHT.value
private const val TIMEOUT_MILLIS = 10_000L

/** The largest system text size the tests use, Android's 200%. */
private const val LARGEST_TEXT_SCALE = 2f

/** More Backs than the editor, the song's details, and the search could ever take, so a Back that does nothing fails rather than loops. */
private const val MAX_BACKS = 4
