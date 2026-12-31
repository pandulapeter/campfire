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

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.song_editor_chord_lines_above
import com.pandulapeter.campfire.presentation.resources.song_editor_keep_chord_lines
import com.pandulapeter.campfire.presentation.resources.song_editor_keep_cropped
import com.pandulapeter.campfire.presentation.resources.song_editor_page_cropped
import com.pandulapeter.campfire.presentation.resources.song_editor_hide_quick_buttons
import com.pandulapeter.campfire.presentation.resources.song_editor_show_quick_buttons
import com.pandulapeter.campfire.screenshots.APP_LANGUAGES
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.KEYBOARD_HEIGHT
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.breaksAWord
import com.pandulapeter.campfire.screenshots.editedText
import com.pandulapeter.campfire.screenshots.openCroppedPage
import com.pandulapeter.campfire.screenshots.openEditor
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.textLayout
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The editor's controls taking the lines a phone has for the song's text: on the smallest phone, with the keyboard down
 * as the editor opens and up while it is typed into, the text field shows at least [MIN_VISIBLE_LINES] of its own lines
 * between the controls above it and the window's bottom or the keyboard. Five lines is the least that still reads as a
 * place to write a song, a verse and the chords over it, rather than a strip under the controls. Above a sideways
 * phone's keyboard the control row gives way, its quick buttons chevron staying in the title row. An offer over the song
 * waits where it would leave less than three lines to type into, or one to read, and is not lost by it.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorRoomTest {

    @Test
    fun `the editor leaves a phone five lines of the song with the keyboard down and up`() = runAppTest(window = TestWindow.PHONE) {
        openEditor()
        assertRoomForText(case = "With the keyboard down")
        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        keyboardHeight = KEYBOARD_HEIGHT
        waitForIdle()
        assertRoomForText(case = "With the keyboard up")
    }

    @Test
    fun `above a sideways phone’s keyboard the control row gives way to its quick buttons chevron in the title row`() = runAppTest(
        window = TestWindow(width = TestWindow.PHONE.height, height = TestWindow.PHONE.width),
    ) {
        openEditor()
        val paneChoice = hasText(string(Res.string.backing_view_visual)) and hasClickAction()
        onNode(paneChoice).assertExists()
        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        keyboardHeight = SIDEWAYS_KEYBOARD_HEIGHT
        waitUntil { onAllNodes(paneChoice).fetchSemanticsNodes().isEmpty() }
        val chevron = (hasContentDescription(string(Res.string.song_editor_show_quick_buttons)) or hasContentDescription(string(Res.string.song_editor_hide_quick_buttons))) and
            hasClickAction()
        onNode(chevron).assertExists()
        val wasExpanded = onAllNodes(hasContentDescription(string(Res.string.song_editor_hide_quick_buttons))).fetchSemanticsNodes().isNotEmpty()
        tap(chevron)
        val toggled = if (wasExpanded) Res.string.song_editor_show_quick_buttons else Res.string.song_editor_hide_quick_buttons
        waitUntil { onAllNodes(hasContentDescription(string(toggled)) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `a window the browser shortens for its keyboard shows what is typed and gets its controls back with its height`() = runAppTest(
        window = TestWindow(width = 568.dp, height = 264.dp),
    ) {
        openEditor()
        val paneChoice = hasText(string(Res.string.backing_view_visual)) and hasClickAction()
        val playButton = hasContentDescription(string(Res.string.metronome_start)) and hasClickAction()
        onNode(paneChoice).assertExists()
        onNode(playButton).assertExists()
        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        resizeWindow(568.dp, SHORTENED_WINDOW_HEIGHT)
        waitUntil { onAllNodes(paneChoice or playButton).fetchSemanticsNodes().isEmpty() }
        waitForIdle()
        val shown = onNode(hasSetTextAction()).fetchSemanticsNode().boundsInRoot.intersect(Rect(0f, 0f, 568f, SHORTENED_WINDOW_HEIGHT.value))
        val layout = textLayout(hasSetTextAction())
        val lines = shown.height / (layout.getLineBottom(0) - layout.getLineTop(0))
        assertTrue(lines >= 2, "Over the browser's keyboard the editor shows ${"%.1f".format(lines)} lines of the song.")
        resizeWindow(568.dp, 264.dp)
        waitUntil { onAllNodes(paneChoice or playButton).fetchSemanticsNodes().size == 2 }
    }

    @Test
    fun `the offers over a cropped page show themselves and lines of the song at every text size in every language`() = APP_LANGUAGES.forEach { language ->
        listOf(1f, 1.3f, 2f).forEach { textScale ->
            runAppTest(window = TestWindow.PHONE, appearance = TestAppearance(language = language, textScale = textScale)) {
                openCroppedPage(text = NEW_SONG, wholePage = "$NEW_SONG\nThe rest of the page", title = NEW_SONG_TITLE)
                val case = "In $language at a text size of $textScale"
                assertRoomUnderOffers(case)
                keyboardHeight = KEYBOARD_HEIGHT
                assertRoomUnderOffers("$case with the keyboard up", isSeen = textScale == 1f)
                resizeWindow(TestWindow.PHONE_ON_ITS_SIDE.width, TestWindow.PHONE_ON_ITS_SIDE.height)
                keyboardHeight = SIDEWAYS_KEYBOARD_HEIGHT
                assertRoomUnderOffers("$case on its side with the keyboard up", isSeen = textScale == 1f)
                keyboardHeight = 0.dp
                assertRoomUnderOffers("$case on its side")
                tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
                assertRoomUnderOffers("$case on its side on Visual", isVisual = true)
                resizeWindow(TestWindow.PHONE.width, TestWindow.PHONE.height)
                assertRoomUnderOffers("$case on Visual", isVisual = true)
                // The second has the room it may have waited for once the first is put away.
                OFFERS.forEach { (words, dismissal) ->
                    assertTrue(isShown(words), "$case, \"${string(words)}\" is not shown.")
                    tap(hasContentDescription(string(dismissal)) and hasClickAction())
                    waitUntil { !isShown(words) }
                }
            }
        }
    }

    @Test
    fun `a page cropped says so above a larger phone’s keyboard on its side`() = runAppTest(window = TestWindow(width = 844.dp, height = 390.dp)) {
        openCroppedPage(text = NEW_SONG, wholePage = "$NEW_SONG\nThe rest of the page", title = NEW_SONG_TITLE)
        keyboardHeight = 200.dp
        assertRoomUnderOffers("On a larger phone's side")
    }

    @Test
    fun `an offer with no room while the title is typed is there after it`() = listOf(TestWindow.PHONE to KEYBOARD_HEIGHT, TestWindow.PHONE_ON_ITS_SIDE to SIDEWAYS_KEYBOARD_HEIGHT).forEach { (window, keyboard) ->
        runAppTest(window = window, appearance = TestAppearance(textScale = 2f)) {
            openCroppedPage(text = NEW_SONG, wholePage = "$NEW_SONG\nThe rest of the page", title = NEW_SONG_TITLE)
            val cropped = OFFERS.keys.first()
            keyboardHeight = keyboard
            waitUntil { !isShown(cropped) }
            onNode(hasSetTextAction()).performTextInput("My own title")
            waitForIdle()
            assertTrue("{title: My own title}" in editedText(), editedText())
            keyboardHeight = 0.dp
            waitUntil { isShown(cropped) }
        }
    }

    private fun AppTestScope.isShown(words: StringResource) =
        onAllNodes(hasText(string(words))).fetchSemanticsNodes().any { it.layoutInfo.isPlaced && it.boundsInRoot.height > 0f }

    /** Checks what the offers shown leave of the pane over the keyboard, that each is whole, and that the first is there where it [isSeen]. */
    private fun AppTestScope.assertRoomUnderOffers(case: String, isSeen: Boolean = true, isVisual: Boolean = false) {
        waitForIdle()
        val shown = OFFERS.filterKeys { isShown(it) }
        assertTrue(!isSeen || OFFERS.keys.first() in shown, "$case, nothing says that the page was cropped.")
        val pane = if (isVisual) SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and hasAnyDescendant(hasText(NEW_SONG_TITLE)) else hasSetTextAction()
        val bounds = onNode(pane).fetchSemanticsNode().boundsInRoot
        val room = minOf(bounds.bottom, windowSize.height - keyboardHeight.value) - bounds.top
        val lineHeight = if (isVisual) 24 * onNode(pane).fetchSemanticsNode().layoutInfo.density.fontScale else textLayout(pane).run { getLineBottom(0) - getLineTop(0) }
        val lines = if (keyboardHeight > 0.dp) MIN_LINES_TYPED_UNDER_OFFERS else MIN_LINES_UNDER_OFFERS
        // The values pinned over the Visual pane's page take most of a single line's room.
        assertTrue(shown.isEmpty() || room >= lines * lineHeight || isVisual && room > 0f, "$case, the offers leave the song $room dp, its lines $lineHeight apart.")
        shown.forEach { (words, dismissal) ->
            val dismiss = onNode(hasContentDescription(string(dismissal)) and hasClickAction()).fetchSemanticsNode()
            assertTrue(dismiss.boundsInRoot.width >= 40f && dismiss.boundsInRoot.height >= 40f, "$case, the X is seen only at ${dismiss.boundsInRoot}.")
            assertTrue(!textLayout(hasText(string(words))).breaksAWord, "$case, \"${string(words)}\" is broken in the middle of a word.")
        }
    }

    /** Checks that the field's part the window shows over the keyboard is at least [MIN_VISIBLE_LINES] of its lines tall. */
    private fun AppTestScope.assertRoomForText(case: String) {
        val field = onNode(hasSetTextAction()).fetchSemanticsNode()
        val layout = textLayout(hasSetTextAction())
        val lineHeight = layout.getLineBottom(0) - layout.getLineTop(0)
        val shown = field.boundsInRoot.intersect(Rect(0f, 0f, TestWindow.PHONE.width.value, TestWindow.PHONE.height.value - keyboardHeight.value))
        val lines = shown.height / lineHeight
        assertTrue(lines >= MIN_VISIBLE_LINES, "$case, the editor shows ${"%.1f".format(lines)} lines of the song ($shown, lines $lineHeight apart).")
    }
}

private const val MIN_VISIBLE_LINES = 5
private const val MIN_LINES_UNDER_OFFERS = 1
private const val MIN_LINES_TYPED_UNDER_OFFERS = 3
private const val NEW_SONG_TITLE = "Campfire offers test"
private val NEW_SONG = (1..40).joinToString("\n") { "[G]Paper boat number $it" } + "\n\n[Am]        [E]\nDown by the river"

/** What each offer says, by what puts it away, from the top one down. */
private val OFFERS = mapOf(
    Res.string.song_editor_page_cropped to Res.string.song_editor_keep_cropped,
    Res.string.song_editor_chord_lines_above to Res.string.song_editor_keep_chord_lines,
)
private val SIDEWAYS_KEYBOARD_HEIGHT = 180.dp

/** What Firefox for Android leaves of the page over its keyboard on the smallest phone on its side. */
private val SHORTENED_WINDOW_HEIGHT = 114.dp
