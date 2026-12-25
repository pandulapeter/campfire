/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.messages

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.importing.ImportResult
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.export_too_large_to_import
import com.pandulapeter.campfire.presentation.resources.import_details
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.textLayout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A message longer than its place at a large text size is read to its end, its action in sight. */
@OptIn(ExperimentalTestApi::class)
internal class LongMessageTest {

    @Test
    fun `a message taller than the window scrolls to its end`() = runAppTest(window = TestWindow(width = 360.dp, height = WINDOW_HEIGHT.dp), appearance = LARGE_UKRAINIAN) {
        mainClock.autoAdvance = false
        runOnIdle { viewModel.messageSink.sendMessage(Message.ExportTooLargeToImport) }
        repeat(FRAMES) { mainClock.advanceTimeByFrame() }
        val message = hasText(string(Res.string.export_too_large_to_import))
        assertFalse(textLayout(message).didOverflowHeight, "The message's end is cut off.")
        val scrolling = onNode(message and hasScrollAction(), useUnmergedTree = true)
        val before = scrolling.fetchSemanticsNode().boundsInRoot
        scrolling.performTouchInput { swipeUp(durationMillis = 200) }
        repeat(FRAMES) { mainClock.advanceTimeByFrame() }
        assertEquals(before, scrolling.fetchSemanticsNode().boundsInRoot, "The bar moved as its message was scrolled.")
        val range = scrolling.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue(range.value() > 0f && range.value() == range.maxValue(), "The message is scrolled to ${range.value()} of ${range.maxValue()}.")
    }

    @Test
    fun `the action of a long message stays in the window`() = runAppTest(window = TestWindow(width = 360.dp, height = WINDOW_HEIGHT.dp), appearance = LARGE_UKRAINIAN) {
        mainClock.autoAdvance = false
        runOnIdle { viewModel.messageSink.sendMessage(Message.ImportFinished(EVERY_COUNT, hasDetails = true)) }
        repeat(FRAMES) { mainClock.advanceTimeByFrame() }
        val action = onNode(hasText(string(Res.string.import_details)) and hasClickAction()).fetchSemanticsNode().boundsInRoot
        assertTrue(action.height > 0f && action.bottom <= WINDOW_HEIGHT, "The action is at $action.")
    }

    private companion object {
        const val FRAMES = 60
        const val WINDOW_HEIGHT = 640f

        /** A result with something in most of its counts, each a line or two of the message. */
        val EVERY_COUNT = ImportResult(
            importedSongFileNames = listOf("a.cho", "b.cho"),
            importedSetlistFileNames = listOf("a.setlist.json"),
            importedStyleFileNames = listOf("a.style.cho"),
            duplicateFileNames = listOf("c.cho", "b.setlist.json"),
            leftOutFileNames = listOf("d.cho"),
            convertedSongFileNames = listOf("a.cho"),
            songsWithFilesLeftOut = listOf(ImportResult.SongWithFilesLeftOut("a.cho", pictureCount = 2, attachmentCount = 1)),
            restoredFileCount = 2,
        )
        val LARGE_UKRAINIAN = TestAppearance(language = AppLanguage.UKRAINIAN, textScale = 2f)
    }
}
