/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.keyboard_shortcuts
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.shortcut_edit
import com.pandulapeter.campfire.presentation.resources.shortcut_move_line
import com.pandulapeter.campfire.presentation.resources.shortcut_new
import com.pandulapeter.campfire.presentation.resources.shortcut_zoom
import com.pandulapeter.campfire.presentation.resources.shortcut_new_section_here
import com.pandulapeter.campfire.presentation.resources.songs
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openEditor
import com.pandulapeter.campfire.screenshots.openPlayingSheet
import com.pandulapeter.campfire.screenshots.openTempoSheet
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class AppKeyboardShortcutsTest {

    @Test
    fun `Ctrl and F opens the songs list's search with nothing on the screen focused`() = runAppTest {
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.F) } }
        waitUntil { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `on a desktop Ctrl and slash opens the keyboard shortcuts sheet`() = runDesktopTest {
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Slash) } }
        waitUntil { onAllNodes(hasText(string(Res.string.keyboard_shortcuts))).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `on a desktop Ctrl and slash in the song editor lists the editor’s line keys`() = runDesktopTest {
        openEditor()
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Slash) } }
        waitUntil { onAllNodes(hasText(string(Res.string.keyboard_shortcuts))).fetchSemanticsNodes().isNotEmpty() }
        listOf(Res.string.shortcut_move_line, Res.string.shortcut_new_section_here).forEach { description ->
            val row = hasText(string(description)) and hasAnyAncestor(isDialog())
            onNode(hasScrollToNodeAction() and hasAnyAncestor(isDialog())).performScrollToNode(row)
            onNode(row).assertExists()
        }
    }

    @Test
    fun `in read only mode the keyboard shortcuts sheet lists no way to add songs`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        extraPreferences = mapOf("isPerformanceModeEnabled" to JsonPrimitive(true)),
    ) {
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Slash) } }
        waitUntil { onAllNodes(hasText(string(Res.string.keyboard_shortcuts))).fetchSemanticsNodes().isNotEmpty() }
        // A song's zoom stays beside where its Edit would be listed.
        val zoom = hasText(string(Res.string.shortcut_zoom)) and hasAnyAncestor(isDialog())
        onNode(hasScrollToNodeAction() and hasAnyAncestor(isDialog())).performScrollToNode(zoom)
        onNode(zoom).assertExists()
        onNode(hasText(string(Res.string.shortcut_edit)) and hasAnyAncestor(isDialog())).assertDoesNotExist()
        onNode(hasText(string(Res.string.shortcut_new)) and hasAnyAncestor(isDialog())).assertDoesNotExist()
    }

    @Test
    fun `with every screen that has a search switched off the keyboard shortcuts sheet lists the other keys`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        extraPreferences = listOf("areSongsEnabled", "areSetlistsEnabled", "isChordLibraryEnabled", "areScalesEnabled").associateWith { JsonPrimitive(false) },
    ) {
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Slash) } }
        waitUntil { onAllNodes(hasText(string(Res.string.keyboard_shortcuts))).fetchSemanticsNodes().isNotEmpty() }
        val firstScreen = hasText(keys(KeyShortcut.SCREEN_1), substring = true) and hasAnyAncestor(isDialog())
        onNode(hasScrollToNodeAction() and hasAnyAncestor(isDialog())).performScrollToNode(firstScreen)
        onNode(firstScreen).assertExists()
    }

    @Test
    fun `on a desktop a question mark opens the keyboard shortcuts sheet with nothing on the screen focused`() = runDesktopTest {
        pressQuestionMark()
        waitUntil { isKeyboardShortcutsSheetShown() }
    }

    @Test
    fun `on a desktop a question mark opens the keyboard shortcuts sheet after a click focused a control`() = runDesktopTest {
        // A mouse click focuses the clickable it lands on, here the selected navigation item.
        val songsItem = hasText(string(Res.string.songs)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        onNode(songsItem).performMouseInput { click() }
        waitForIdle()
        pressQuestionMark()
        waitUntil { isKeyboardShortcutsSheetShown() }
    }

    @Test
    fun `on a desktop a question mark typed into the songs search opens no keyboard shortcuts sheet`() = runDesktopTest {
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.F) } }
        waitUntil { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        // A bare key-down, as the desktop sends one before the event that types the character.
        pressQuestionMark()
        waitForIdle()
        assertTrue(!isKeyboardShortcutsSheetShown())
    }

    @Test
    fun `on a desktop Ctrl and 2 switches to the second screen`() = runDesktopTest {
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Two) } }
        val setlistsItem = hasText(string(Res.string.setlists)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        waitUntil { onAllNodes(setlistsItem and isSelected()).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `U opens the tuner sheet over a song`() = runAppTest {
        openSong()
        waitForIdle()
        onRoot().performKeyInput { pressKey(Key.U) }
        waitUntil { viewModel.dialogHost.visibleDialog.value is DialogType.Tuner }
    }

    @Test
    fun `U over the Playing sheet opens the tuner over it`() = runAppTest {
        openSong()
        openPlayingSheet()
        waitForIdle()
        // The sheet is a layer of its own, with the focus in it.
        onAllNodes(isRoot()).onLast().performKeyInput { pressKey(Key.U) }
        waitUntil { viewModel.dialogHost.visibleDialog.value is DialogType.Tuner }
    }

    @Test
    fun `U over the Tempo sheet opens the tuner over it and stops the click`() = runAppTest {
        openSong()
        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        waitUntil { viewModel.metronomeController.metronomePlayback.value is MetronomePlayback.Playing }
        openTempoSheet()
        waitForIdle()
        // The sheet is a layer of its own, with the focus in it.
        onAllNodes(isRoot()).onLast().performKeyInput { pressKey(Key.U) }
        waitUntil { viewModel.dialogHost.visibleDialog.value is DialogType.Tuner }
        assertTrue(viewModel.metronomeController.metronomePlayback.value !is MetronomePlayback.Playing)
    }

    @Test
    fun `U again closes the tuner sheet it opened`() = runAppTest {
        openSong()
        waitForIdle()
        onRoot().performKeyInput { pressKey(Key.U) }
        waitUntil { viewModel.dialogHost.visibleDialog.value is DialogType.Tuner }
        waitForIdle()
        // The sheet is a layer of its own, with the focus in it.
        onAllNodes(isRoot()).onLast().performKeyInput { pressKey(Key.U) }
        waitUntil { viewModel.dialogHost.visibleDialog.value == null }
    }

    private fun AppTestScope.pressQuestionMark() = onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Slash) } }

    private fun AppTestScope.isKeyboardShortcutsSheetShown() = onAllNodes(hasText(string(Res.string.keyboard_shortcuts))).fetchSemanticsNodes().isNotEmpty()

    private fun runDesktopTest(test: suspend AppTestScope.() -> Unit) = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        test = test,
    )
}
