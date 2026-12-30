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
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.song_editor_hide_quick_buttons
import com.pandulapeter.campfire.presentation.resources.song_editor_show_quick_buttons
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.KEYBOARD_HEIGHT
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openEditor
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.textLayout
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The editor's controls taking the lines a phone has for the song's text: on the smallest phone, with the keyboard down
 * as the editor opens and up while it is typed into, the text field shows at least [MIN_VISIBLE_LINES] of its own lines
 * between the controls above it and the window's bottom or the keyboard. Five lines is the least that still reads as a
 * place to write a song, a verse and the chords over it, rather than a strip under the controls. Above a sideways
 * phone's keyboard the control row gives way, its quick buttons chevron staying in the title row.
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
private val SIDEWAYS_KEYBOARD_HEIGHT = 180.dp

/** What Firefox for Android leaves of the page over its keyboard on the smallest phone on its side. */
private val SHORTENED_WINDOW_HEIGHT = 114.dp
