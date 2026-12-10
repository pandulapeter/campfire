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

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_step_chord
import com.pandulapeter.campfire.presentation.resources.backing_step_choice
import com.pandulapeter.campfire.presentation.resources.backing_step_fifth
import com.pandulapeter.campfire.presentation.resources.backing_step_held_chord
import com.pandulapeter.campfire.presentation.resources.backing_step_hold
import com.pandulapeter.campfire.presentation.resources.backing_step_muted_stroke
import com.pandulapeter.campfire.presentation.resources.backing_step_octave
import com.pandulapeter.campfire.presentation.resources.backing_step_rest
import com.pandulapeter.campfire.presentation.resources.backing_step_root
import com.pandulapeter.campfire.presentation.resources.backing_step_set
import com.pandulapeter.campfire.presentation.resources.backing_step_seventh
import com.pandulapeter.campfire.presentation.resources.backing_step_third
import com.pandulapeter.campfire.presentation.resources.backing_step_upstroke
import com.pandulapeter.campfire.presentation.resources.backing_track_step
import com.pandulapeter.campfire.presentation.resources.instrument_bass
import com.pandulapeter.campfire.presentation.resources.instrument_guitar
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The step grid's value strip on the Backing screen's first built-in, Boom-chuck (a bass `R . 5 .`, a guitar `. x . x`):
 * a tap writes the strip's value and a second rests it, the strip follows the track last touched, it keeps one row at
 * 360 dp at the largest text, and it runs with the app's direction while the rows run from the left.
 */
internal class BackingValueStripTest {

    @Test
    fun `a tap writes the strip’s value, a second rests it, and Undo leaves the value picked`() = runAppTest {
        openBacking()
        val bass = { number: Int -> step(string(Res.string.instrument_bass), number) }
        onNode(segment(Res.string.backing_step_root, "R") and isSelected()).assertExists("The strip does not start on the bass's root.")
        assertEquals(9, onAllNodes(isSegmentOf(MELODIC)).fetchSemanticsNodes().size)

        onNode(bass(3)).performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { stateOf(bass(3)) == string(Res.string.backing_step_root) }
        onNode(bass(3)).performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { stateOf(bass(3)) == string(Res.string.backing_step_rest) }

        tap(segment(Res.string.backing_step_fifth, "5"))
        val setTo = { word: StringResource -> string(Res.string.backing_step_set, string(word)) }
        assertEquals(setTo(Res.string.backing_step_fifth), clickLabelOf(bass(1)))
        onNode(bass(3)).performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { stateOf(bass(3)) == string(Res.string.backing_step_fifth) }
        assertEquals(setTo(Res.string.backing_step_rest), clickLabelOf(bass(3)))

        tap(hasContentDescription(string(Res.string.song_editor_undo)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { stateOf(bass(3)) == string(Res.string.backing_step_rest) }
        onNode(segment(Res.string.backing_step_fifth, "5") and isSelected()).assertExists("Undo took the strip's value back.")
    }

    @Test
    fun `a tap on another track writes its own value and the strip follows it`() = runAppTest {
        openBacking()
        val guitar = step(string(Res.string.instrument_guitar), 1)
        onNode(guitar).performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { stateOf(guitar) == string(Res.string.backing_step_chord) }
        assertEquals(11, onAllNodes(isSegmentOf(STRUMMED)).fetchSemanticsNodes().size)
        onNode(segment(Res.string.backing_step_upstroke, "u")).assertExists()
        onNode(segment(Res.string.backing_step_chord, "x") and isSelected()).assertExists("The strip does not serve the guitar.")
    }

    @Test
    fun `the strip keeps one row inside a phone’s window at the largest text`() = runAppTest(appearance = TestAppearance(textScale = 2f)) {
        openBacking()
        val guitar = step(string(Res.string.instrument_guitar), 1)
        onNode(guitar).performScrollTo()
        onNode(guitar).performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isSegmentOf(STRUMMED)).fetchSemanticsNodes().size == 11 }
        onNode(segment(Res.string.backing_step_rest, "·")).performScrollTo()
        val window = onRoot().getBoundsInRoot()
        val segments = onAllNodes(isSegmentOf(STRUMMED)).fetchSemanticsNodes().map { it.boundsInRoot }
        assertTrue(segments.all { it.left >= 0f && it.right <= window.right.value }, "A segment is outside the window: $segments")
        assertEquals(1, segments.map { it.top }.distinct().size, "The strip wrapped: $segments")
    }

    @Test
    fun `the strip runs with the app’s direction and the rows from the left in Hebrew`() = runAppTest(
        appearance = TestAppearance(language = AppLanguage.HEBREW),
    ) {
        openBacking()
        val rest = onNode(segment(Res.string.backing_step_rest, "·")).getBoundsInRoot()
        val hold = onNode(segment(Res.string.backing_step_hold, "-")).getBoundsInRoot()
        assertTrue(rest.left > hold.left, "The strip's first segment is not on the right.")
        val bass = { number: Int -> step(string(Res.string.instrument_bass), number) }
        assertTrue(onNode(bass(1)).getBoundsInRoot().right <= onNode(bass(2)).getBoundsInRoot().left, "Step 1 is not left of step 2.")
    }

    private fun AppTestScope.step(track: String, number: Int) =
        hasContentDescription(text(Res.string.backing_track_step, track, number.toString())) and hasClickAction()

    private fun AppTestScope.segment(word: StringResource, token: String) =
        hasContentDescription(string(Res.string.backing_step_choice, string(word), token)) and hasClickAction()

    /** The strip's segments, each named by one of [choices]' word and token. */
    private fun AppTestScope.isSegmentOf(choices: List<Pair<StringResource, String>>): SemanticsMatcher {
        val names = choices.map { (word, token) -> string(Res.string.backing_step_choice, string(word), token) }.toSet()
        return SemanticsMatcher("a segment of the strip") { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { it in names }
        } and hasClickAction()
    }

    private fun AppTestScope.stateOf(step: SemanticsMatcher) = onNode(step).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    private fun AppTestScope.clickLabelOf(step: SemanticsMatcher) = onNode(step).fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick)?.label
}

private const val TIMEOUT_MILLIS = 10_000L

private val MELODIC = listOf(
    Res.string.backing_step_rest to "·",
    Res.string.backing_step_root to "R",
    Res.string.backing_step_third to "3",
    Res.string.backing_step_fifth to "5",
    Res.string.backing_step_seventh to "7",
    Res.string.backing_step_octave to "8",
    Res.string.backing_step_chord to "x",
    Res.string.backing_step_held_chord to "~",
    Res.string.backing_step_hold to "-",
)

private val STRUMMED = MELODIC.take(7) + listOf(Res.string.backing_step_upstroke to "u", Res.string.backing_step_muted_stroke to "m") + MELODIC.drop(7)
