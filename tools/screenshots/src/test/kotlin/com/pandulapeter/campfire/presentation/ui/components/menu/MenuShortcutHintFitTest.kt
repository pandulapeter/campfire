/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.menu

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.songs_create_song
import com.pandulapeter.campfire.presentation.resources.songs_new_song
import com.pandulapeter.campfire.presentation.resources.songs_paste_from_clipboard
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.isWhole
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.textLayout
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The keys beside a menu's entries, on the smallest phone with a keyboard attached: whole on one line, or not there. */
@OptIn(ExperimentalTestApi::class)
internal class MenuShortcutHintFitTest {

    @Test
    fun `a menu on a phone shows the keys of its entries`() = runAppTest(platform = ImpersonatedPlatform.WINDOWS) {
        tap(hasContentDescription(string(Res.string.songs_new_song)))
        ENTRIES.forEach { (entry, shortcut) ->
            assertNameIsWhole(entry)
            assertEquals(1, shownHints(shortcut).size, "The keys of $shortcut are not shown.")
        }
    }

    @Test
    fun `the keys give way to the names of a menu’s entries at the largest text size`() = runAppTest(
        platform = ImpersonatedPlatform.WINDOWS,
        appearance = TestAppearance(textScale = 2f),
        window = TestWindow.PHONE,
    ) {
        tap(hasContentDescription(string(Res.string.songs_new_song)))
        ENTRIES.forEach { (entry, shortcut) ->
            assertNameIsWhole(entry)
            shownHints(shortcut).forEach { hint ->
                val layout = hint.textLayout
                assertTrue(layout.lineCount == 1 && layout.isWhole, "The keys of $shortcut take ${layout.lineCount} lines of ${hint.size.width}.")
            }
        }
    }

    private fun AppTestScope.assertNameIsWhole(entry: StringResource) {
        val name = string(entry)
        // The songs screen under the menu may say the same in its own hint.
        val shown = onAllNodes(hasText(name), useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue(shown.isNotEmpty() && shown.all { it.textLayout.isWhole }, "\"$name\" is cut off.")
    }

    private fun AppTestScope.shownHints(shortcut: KeyShortcut): List<SemanticsNode> =
        onAllNodes(hasText(keys(shortcut), substring = true), useUnmergedTree = true).fetchSemanticsNodes().filter { it.size.width > 0 }

    private companion object {
        val ENTRIES = listOf(Res.string.songs_create_song to KeyShortcut.NEW, Res.string.songs_paste_from_clipboard to KeyShortcut.PASTE)
    }
}
