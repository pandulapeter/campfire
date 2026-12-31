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

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_bar
import com.pandulapeter.campfire.presentation.resources.backing_bar_halves
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_increase
import com.pandulapeter.campfire.presentation.resources.visual_note_boxed
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.WRITE_TIMEOUT_MILLIS
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertEquals

/** The sheets of the editor's Visual pane that write each pick at once, picked in while they slide out: the song stays as it was closed on. */
@OptIn(ExperimentalTestApi::class)
internal class SheetsSlidingOutTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a change’s tempo is not stepped`() = assertRests(
        opener = { hasContentDescription(string(Res.string.song_details_tempo, "140")) },
        pick = { hasContentDescription(string(Res.string.song_details_tempo_increase)) },
    )

    @Test
    fun `a note’s look is not changed`() = assertRests(opener = { hasText(NOTE) }, pick = { hasText(string(Res.string.visual_note_boxed)) })

    @Test
    fun `a bar’s part is not halved`() = assertRests(opener = { hasContentDescription(string(Res.string.backing_bar, 1)) }, pick = { hasText(string(Res.string.backing_bar_halves)) })

    private fun assertRests(opener: AppTestScope.() -> SemanticsMatcher, pick: AppTestScope.() -> SemanticsMatcher) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        runOnIdle { viewModel.editorSession.openEditor(SONG_PATH.substringAfter('/')) }
        val visual = hasText(string(Res.string.backing_view_visual)) and hasClickAction()
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { onAllNodes(visual).fetchSemanticsNodes().isNotEmpty() }
        tap(visual)
        val chip = opener() and hasClickAction() and !inSheet
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { onAllNodes(chip).fetchSemanticsNodes().isNotEmpty() }
        onNode(chip).performScrollTo()
        tap(chip)
        val picked = pick() and hasClickAction() and inSheet
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { onAllNodes(picked).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        val text = viewModel.editorSession.editorDraft.value?.text
        mainClock.autoAdvance = false
        onNode(hasContentDescription(string(Res.string.close)) and hasClickAction() and inSheet).performClick()
        repeat(2) { mainClock.advanceTimeByFrame() }
        // As a screen reader presses it, wherever the sheet is by now.
        onNode(picked).performSemanticsAction(SemanticsActions.OnClick)
        mainClock.autoAdvance = true
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        waitForIdle()
        assertEquals(text, viewModel.editorSession.editorDraft.value?.text)
    }

    private companion object {
        const val NOTE = "Softly now"
        const val SONG_PATH = "songs/campfire_tests-sliding_sheets.cho"
        const val SONG = "{title: Sliding sheets}\n{artist: Campfire Tests}\n{tempo: 100}\n\n{start_of_verse}\n[G]Paper boat\n{tempo: 140}\n[C]Drifting\n{comment: $NOTE}\n{end_of_verse}\n\n{start_of_grid}\n| G . . . | C . . . |\n{end_of_grid}\n"
    }
}
