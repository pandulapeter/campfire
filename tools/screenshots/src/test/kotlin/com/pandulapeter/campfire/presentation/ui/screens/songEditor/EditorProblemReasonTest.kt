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

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.field_problem_unknown_tune_instrument
import com.pandulapeter.campfire.presentation.resources.field_problem_unreadable_cell
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test

/**
 * A finger never hovers, so the reason a stretch in the error colour is one, which a mouse resting on it shows, is shown
 * where the caret is placed in it as well, and goes as the text changes.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorProblemReasonTest {

    @Test
    fun `the caret placed in a stretch in the error colour shows why, until the text changes`() = runAppTest {
        openEditor()
        typeAndShowReason(text = GRID, stretch = UNREADABLE_CELL, reason = string(Res.string.field_problem_unreadable_cell))
        onNode(hasSetTextAction() and !hasAnyAncestor(isDialog())).performTextInput("x")
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.field_problem_unreadable_cell))).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `a tune’s melody named for an instrument Campfire does not play says which one plays it instead`() = runAppTest {
        openEditor()
        typeAndShowReason(text = TUNE, stretch = UNKNOWN_TUNE_INSTRUMENT, reason = string(Res.string.field_problem_unknown_tune_instrument))
    }

    /** [text] typed at the start of the field, and the caret placed in its [stretch] until the field names [reason]. */
    private fun AppTestScope.typeAndShowReason(text: String, stretch: String, reason: String) {
        val field = onNode(hasSetTextAction() and !hasAnyAncestor(isDialog()))
        field.performTouchInput { click() }
        field.performTextInputSelection(TextRange(0))
        field.performTextInput(text)
        waitForIdle()
        val offset = fieldText().indexOf(stretch) + 1
        // The problems are read once typing rests, so the caret is moved into the stretch until they are there to name,
        // each time for longer than the tooltip waits before it shows.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            field.performTextInputSelection(TextRange(0))
            field.performTextInputSelection(TextRange(offset))
            mainClock.advanceTimeBy(TOOLTIP_WAIT_MILLIS)
            waitForIdle()
            onAllNodes(hasText(reason)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun AppTestScope.fieldText() =
        onNode(hasSetTextAction() and !hasAnyAncestor(isDialog())).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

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

private const val RISING_SUN_TITLE = "House of the Rising Sun"
private const val UNREADABLE_CELL = "Qz"
private const val GRID = "{start_of_grid}\n| G . $UNREADABLE_CELL . |\n{end_of_grid}\n"
private const val UNKNOWN_TUNE_INSTRUMENT = "kazoo"
private const val TUNE = "{start_of_abc}\n{x_campfire_tune: instrument=\"$UNKNOWN_TUNE_INSTRUMENT\"}\nX:1\nK:C\nCDEF|\n{end_of_abc}\n"
private const val TIMEOUT_MILLIS = 10_000L
private const val TOOLTIP_WAIT_MILLIS = 1_000L
