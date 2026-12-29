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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_actions
import com.pandulapeter.campfire.presentation.resources.backing_add_bar
import com.pandulapeter.campfire.presentation.resources.backing_add_section
import com.pandulapeter.campfire.presentation.resources.backing_add_track
import com.pandulapeter.campfire.presentation.resources.backing_bar
import com.pandulapeter.campfire.presentation.resources.backing_bass
import com.pandulapeter.campfire.presentation.resources.backing_chart_replace_chart
import com.pandulapeter.campfire.presentation.resources.backing_discard_changes_title
import com.pandulapeter.campfire.presentation.resources.backing_new_style
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_start_over
import com.pandulapeter.campfire.presentation.resources.backing_style
import com.pandulapeter.campfire.presentation.resources.backing_style_built_in
import com.pandulapeter.campfire.presentation.resources.backing_track_mute
import com.pandulapeter.campfire.presentation.resources.backing_track_solo
import com.pandulapeter.campfire.presentation.resources.backing_track_step
import com.pandulapeter.campfire.presentation.resources.cancel
import com.pandulapeter.campfire.presentation.resources.metronome_time_signature
import com.pandulapeter.campfire.presentation.resources.read_only_mark
import com.pandulapeter.campfire.presentation.resources.settings
import com.pandulapeter.campfire.presentation.resources.song_editor_discard
import com.pandulapeter.campfire.presentation.resources.song_editor_redo
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Read only mode on the Backing screen: its draft is played, mixed, and given another chart to play, a chart changed by
 * hand never lost without a question, and nothing of it is edited.
 */
@OptIn(ExperimentalTestApi::class)
internal class BackingReadOnlyTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `the draft is shown whole with nothing that edits it`() = runReadOnlyTest {
        val bar = hasContentDescription(string(Res.string.backing_bar, 1))
        val step = hasContentDescription(text(Res.string.backing_track_step, string(Res.string.backing_bass), "1"))
        listOf(bar, step, hasContentDescription(string(Res.string.metronome_time_signature)), hasText("120 BPM")).forEach { value ->
            assertShown(value, isShown = true)
            assertShown(value and hasClickAction(), isShown = false)
        }
        listOf(
            string(Res.string.song_editor_undo),
            string(Res.string.song_editor_redo),
            string(Res.string.backing_add_bar),
            string(Res.string.backing_add_section),
            string(Res.string.backing_add_track),
            text(Res.string.backing_section_edit, VERSE),
        ).forEach { edit -> assertShown((hasContentDescription(edit) or hasText(edit)) and hasClickAction(), isShown = false) }
        assertShown(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction(), isShown = true)

        onNode(step).performTouchInput { click() }
        onAllNodes(bar).onFirst().performTouchInput { click() }
        waitForIdle()
        assertShown(isDialog(), isShown = false)
        assertEquals(DRAFT, storedBackingDraft())

        tap(hasContentDescription(string(Res.string.backing_actions)) and hasClickAction())
        val inMenu = hasAnyAncestor(isPopup())
        assertShown(hasText(string(Res.string.settings)) and inMenu, isShown = true)
        listOf(Res.string.backing_new_style, Res.string.backing_start_over).forEach { assertShown(hasText(string(it)) and inMenu, isShown = false) }
    }

    @Test
    fun `a track’s head opens its mix alone`() = runReadOnlyTest {
        tap(hasText(string(Res.string.backing_bass)) and hasClickAction())
        listOf(Res.string.backing_track_mute, Res.string.backing_track_solo).forEach { assertShown(hasText(string(it)) and inSheet, isShown = true) }
        assertShown(hasText(string(Res.string.backing_bass)) and hasClickAction() and inSheet, isShown = false)
        tap(hasText(string(Res.string.backing_track_mute)) and inSheet)
        waitForIdle()
        assertEquals(DRAFT, storedBackingDraft())
    }

    @Test
    fun `a chart changed by hand is replaced only once its loss is confirmed and one just taken without a question`() = runReadOnlyTest {
        pick(BLUES)
        val question = hasText(string(Res.string.backing_discard_changes_title))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(question).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText(string(Res.string.cancel)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertEquals(DRAFT, storedBackingDraft())

        pick(BLUES)
        tap(hasText(string(Res.string.song_editor_discard)) and hasClickAction() and inSheet)
        waitForLibrary { storedBackingDraft()?.contains("C7") == true }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val taken = storedBackingDraft()

        // The key goes to nobody: Undo is not on the screen either.
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        waitForIdle()
        assertEquals(taken, storedBackingDraft())

        pick(MINOR_BLUES)
        waitForLibrary { storedBackingDraft() != taken }
        assertShown(question, isShown = false)
    }

    @Test
    fun `a style held nowhere but in the draft is replaced only once its loss is confirmed`() = runReadOnlyTest {
        val question = hasText(string(Res.string.backing_discard_changes_title))
        pickStyle("Folk")
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(question).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText(string(Res.string.cancel)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertEquals(DRAFT, storedBackingDraft())

        pickStyle("Folk")
        tap(hasText(string(Res.string.song_editor_discard)) and hasClickAction() and inSheet)
        waitForLibrary { storedBackingDraft()?.contains("Mine") == false }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val taken = storedBackingDraft()

        pickStyle("Boom-chuck")
        waitForLibrary { storedBackingDraft() != taken }
        assertShown(question, isShown = false)
    }

    private fun AppTestScope.pickStyle(name: String) {
        tap(hasClickLabel(string(Res.string.backing_style)))
        tap(hasText(string(Res.string.backing_style_built_in)) and hasClickAction() and inSheet)
        tap(hasText(name) and hasClickAction() and inSheet)
    }

    private fun runReadOnlyTest(test: suspend AppTestScope.() -> Unit) = runAppTest(
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to DRAFT),
        extraPreferences = mapOf("isPerformanceModeEnabled" to JsonPrimitive(true)),
    ) {
        openBacking()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.read_only_mark))).fetchSemanticsNodes().isNotEmpty() }
        test()
    }

    private fun AppTestScope.pick(progression: String) {
        tap(hasText(string(Res.string.backing_chart_replace_chart)) and hasClickAction())
        tap(hasText(progression) and hasClickAction() and inSheet)
    }

    private fun AppTestScope.assertShown(matcher: SemanticsMatcher, isShown: Boolean) =
        assertEquals(isShown, onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty(), matcher.description)

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val VERSE = "Verse"
        const val BLUES = "12-bar blues"
        const val MINOR_BLUES = "Minor blues"
        val DRAFT = listOf(
            "{tempo: 120}",
            "{time: 4/4}",
            "{key: G}",
            "{x_campfire_style: Mine}",
            "{x_campfire_start_of_style: label=\"Mine\" time=\"4/4\"}",
            "{x_campfire_track: bass: R . 5 .}",
            "{x_campfire_end_of_style}",
            "{start_of_grid: $VERSE}",
            "| G . . . |",
            "{end_of_grid}",
        ).joinToString("\n", postfix = "\n")
    }
}
