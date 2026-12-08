/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_bar
import com.pandulapeter.campfire.presentation.resources.backing_chart
import com.pandulapeter.campfire.presentation.resources.backing_groove
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The Backing screen's Visual / Text choice: Text is the whole draft, its style and its chart, in the editor's field, the
 * choice the device's, kept through a second start; what is typed there is read back in Visual, a run of it one undo step.
 */
@OptIn(ExperimentalTestApi::class)
internal class BackingTextTest {

    @Test
    fun `Text shows the whole draft in a field and the choice is kept through a second start`() = runAppTest {
        openBacking()
        tap(hasContentDescription(string(Res.string.backing_view_text)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(draftField()).fetchSemanticsNodes().isNotEmpty() }
        onNode(draftField() and hasText("{x_campfire_style:", substring = true) and hasText(BackingDraftText.STARTING_GRID, substring = true))
            .assertExists()
        assertTrue(isGone(Res.string.backing_groove) && isGone(Res.string.backing_chart), "Text still shows the Visual side's parts.")
        waitForLibrary { storedPreferences()["isBackingTextShown"]?.toString() == "true" }

        restart()
        openBacking()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(draftField()).fetchSemanticsNodes().isNotEmpty() }
        tap(hasContentDescription(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { !isGone(Res.string.backing_groove) && onAllNodes(draftField()).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `a chord typed into a grid is read back in Visual and its run of typing is one undo step`() = runAppTest {
        openBacking()
        tap(hasContentDescription(string(Res.string.backing_view_text)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(draftField()).fetchSemanticsNodes().isNotEmpty() }
        val field = onNode(draftField())
        val typed = field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text
        // Two keystrokes in a row, C turned into A and then Am, the way a typist changes a chord. The rest that ends a run
        // of typing is real time on the view model's thread, which a slow machine can let pass between the two, so it is
        // held back until both have landed.
        val draft = viewModel.metronomeController.backingDraft
        draft.isTypingRestAllowed.value = false
        field.performTextReplacement(typed.replace("| C . . .", "| A . . ."))
        field.performTextReplacement(typed.replace("| C . . .", "| Am . . ."))
        waitForLibrary { storedBackingDraft()?.contains("| G . . . | Am . . . |") == true }
        draft.isTypingRestAllowed.value = true

        tap(hasContentDescription(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(laneBar(2)).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { barChord(2) == "Am" }

        tap(hasContentDescription(string(Res.string.song_editor_undo)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { barChord(2) == "C" }
        waitForLibrary { storedBackingDraft()?.contains(BackingDraftText.STARTING_GRID) == true }
    }

    private fun AppTestScope.laneBar(number: Int) = hasContentDescription(string(Res.string.backing_bar, number)) and hasClickAction()

    private fun AppTestScope.barChord(number: Int) =
        onNode(laneBar(number)).apply { performScrollTo() }.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    private fun draftField() = hasSetTextAction() and hasText("{start_of_grid", substring = true)

    private fun AppTestScope.isGone(title: StringResource) =
        onAllNodes(hasText(string(title))).fetchSemanticsNodes().isEmpty()

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
