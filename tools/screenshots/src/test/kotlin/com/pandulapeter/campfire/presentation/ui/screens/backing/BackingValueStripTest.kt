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
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_track
import com.pandulapeter.campfire.presentation.resources.backing_kick
import com.pandulapeter.campfire.presentation.resources.backing_step_choice
import com.pandulapeter.campfire.presentation.resources.backing_step_chord
import com.pandulapeter.campfire.presentation.resources.backing_step_downstroke
import com.pandulapeter.campfire.presentation.resources.backing_step_fifth
import com.pandulapeter.campfire.presentation.resources.backing_step_fourth
import com.pandulapeter.campfire.presentation.resources.backing_step_held_chord
import com.pandulapeter.campfire.presentation.resources.backing_step_hit
import com.pandulapeter.campfire.presentation.resources.backing_step_hold
import com.pandulapeter.campfire.presentation.resources.backing_step_muted_stroke
import com.pandulapeter.campfire.presentation.resources.backing_step_octave
import com.pandulapeter.campfire.presentation.resources.backing_step_rest
import com.pandulapeter.campfire.presentation.resources.backing_step_root
import com.pandulapeter.campfire.presentation.resources.backing_step_second
import com.pandulapeter.campfire.presentation.resources.backing_step_set
import com.pandulapeter.campfire.presentation.resources.backing_step_strip
import com.pandulapeter.campfire.presentation.resources.backing_step_seventh
import com.pandulapeter.campfire.presentation.resources.backing_step_sixth
import com.pandulapeter.campfire.presentation.resources.backing_step_third
import com.pandulapeter.campfire.presentation.resources.backing_step_upstroke
import com.pandulapeter.campfire.presentation.resources.backing_steps_eighths
import com.pandulapeter.campfire.presentation.resources.backing_steps_per_beat
import com.pandulapeter.campfire.presentation.resources.backing_track_clear
import com.pandulapeter.campfire.presentation.resources.backing_track_every_beat
import com.pandulapeter.campfire.presentation.resources.backing_track_every_step
import com.pandulapeter.campfire.presentation.resources.backing_track_select
import com.pandulapeter.campfire.presentation.resources.backing_track_settings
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
 * The step grid's value strip on the Backing screen's first built-in, Boom-chuck (a bass `R . 5 .`, a guitar `. x .
 * x`): a tap writes the strip's value and a second rests it, the strip follows the track last touched or whose head
 * was tapped, it keeps one row at 360 dp at the largest text, and it runs with the app's direction while the rows run
 * from the left.
 */
internal class BackingValueStripTest {

    @Test
    fun `a tap writes the strip’s value, a second rests it, and Undo leaves the value picked`() = runAppTest {
        openBacking()
        val bass = { number: Int -> step(string(Res.string.instrument_bass), number) }
        onNode(segment(Res.string.backing_step_root, "R") and isSelected()).assertExists("The strip does not start on the bass's root.")
        assertEquals(12, onAllNodes(isSegmentOf(MELODIC)).fetchSemanticsNodes().size)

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
    fun `a sixth picked on the strip is written into a bass step and the draft`() = runAppTest {
        openBacking()
        val bass = step(string(Res.string.instrument_bass), 3)
        tap(segment(Res.string.backing_step_sixth, "6"))
        onNode(bass).performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { stateOf(bass) == string(Res.string.backing_step_sixth) }
        waitForLibrary { storedBackingDraft()?.lines()?.any { it.startsWith("{x_campfire_track: bass:") && " 6 " in it } == true }
    }

    @Test
    fun `a tap on another track writes its own value and the strip follows it`() = runAppTest {
        openBacking()
        val guitar = step(string(Res.string.instrument_guitar), 1)
        onNode(guitar).performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { stateOf(guitar) == string(Res.string.backing_step_downstroke) }
        assertEquals(14, onAllNodes(isSegmentOf(STRUMMED)).fetchSemanticsNodes().size)
        onNode(segment(Res.string.backing_step_upstroke, "↑")).assertExists()
        onNode(segment(Res.string.backing_step_downstroke, "↓") and isSelected()).assertExists("The strip does not serve the guitar.")
    }

    @Test
    fun `a track just added is the one the strip serves`() = runAppTest {
        openBacking()
        val kick = string(Res.string.backing_kick)
        tap(hasText(string(Res.string.backing_add_track)) and hasClickAction())
        tap(hasText(kick) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(trackHead(kick)).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(true, onNode(trackHead(kick)).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected))
    }

    @Test
    fun `a tap on a track’s head selects it for the strip and a second opens its sheet`() = runAppTest {
        openBacking()
        val guitar = string(Res.string.instrument_guitar)
        val head = trackHead(guitar)
        onNode(head).performScrollTo()
        onNode(trackHead(string(Res.string.instrument_bass)) and isSelected()).assertExists("The first editable track is not selected.")
        assertEquals(string(Res.string.backing_track_select), clickLabelOf(head))
        val actions = onNode(head).fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }
        assertEquals(listOf(string(Res.string.backing_track_settings)), actions, "The head offers no way to its sheet.")

        tap(head)
        onNode(head and isSelected()).assertExists("The guitar's head is not selected.")
        onNode(hasContentDescription(text(Res.string.backing_step_strip, guitar))).assertExists("The strip does not name the guitar.")
        assertEquals(14, onAllNodes(isSegmentOf(STRUMMED)).fetchSemanticsNodes().size)
        assertTrue(onAllNodes(hasText(string(Res.string.backing_track_clear))).fetchSemanticsNodes().isEmpty(), "The first tap opened the sheet.")

        assertEquals(string(Res.string.backing_track_settings), clickLabelOf(head))
        tap(head)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_track_clear))).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `the strip keeps one row inside a phone’s window at the largest text`() = runAppTest(appearance = TestAppearance(textScale = 2f)) {
        openBacking()
        val guitar = step(string(Res.string.instrument_guitar), 1)
        onNode(guitar).performScrollTo()
        onNode(guitar).performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isSegmentOf(STRUMMED)).fetchSemanticsNodes().size == 14 }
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

    @Test
    fun `a track’s sheet puts its value on every beat or every step and clears it`() = runAppTest {
        openBacking()
        val pill = SemanticsMatcher("picks the steps per beat") { node ->
            node.config.getOrNull(SemanticsActions.OnClick)?.label == string(Res.string.backing_steps_per_beat)
        }
        val kick = string(Res.string.backing_kick)
        val hitName = string(Res.string.backing_step_choice, string(Res.string.backing_step_hit), "x")
        val everyBeat = hasText(string(Res.string.backing_track_every_beat, hitName)) and hasClickAction()
        val everyStep = hasText(string(Res.string.backing_track_every_step, hitName)) and hasClickAction()
        tap(hasText(string(Res.string.backing_add_track)) and hasClickAction())
        tap(hasText(kick) and hasClickAction())
        openSheet(kick)
        onNode(everyStep).assertExists("The kick's sheet offers no value on every step at quarters.")
        assertTrue(onAllNodes(everyBeat).fetchSemanticsNodes().isEmpty(), "Every beat is offered where a beat is one step.")
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(everyStep).fetchSemanticsNodes().isEmpty() }

        onNode(pill).performScrollTo()
        tap(pill)
        tap(hasText(string(Res.string.backing_steps_eighths)) and hasClickAction() and hasAnyAncestor(isPopup()))
        val cell = { number: Int -> step(kick, number) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(cell(8)).fetchSemanticsNodes().isNotEmpty() }
        openSheet(kick)
        tap(everyBeat)
        val hit = string(Res.string.backing_step_hit)
        val rest = string(Res.string.backing_step_rest)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(everyBeat).fetchSemanticsNodes().isEmpty() && stateOf(cell(1)) == hit }
        assertEquals(List(4) { listOf(hit, rest) }.flatten(), (1..8).map { stateOf(cell(it)) })

        tap(hasContentDescription(string(Res.string.song_editor_undo)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (1..8).all { stateOf(cell(it)) == rest } }

        openSheet(kick)
        tap(everyStep)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (1..8).all { stateOf(cell(it)) == hit } }
        openSheet(kick)
        tap(hasText(string(Res.string.backing_track_clear)) and hasClickAction())
        // The track's tokens are aligned with the others', so the line is matched without its spacing.
        waitForLibrary { storedBackingDraft()?.lines()?.any { it.replace(" ", "") == "{x_campfire_track:kick:........}" } == true }
    }

    private fun AppTestScope.openSheet(track: String) {
        openTrackSheet(track)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_track_clear))).fetchSemanticsNodes().isNotEmpty() }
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
    Res.string.backing_step_second to "2",
    Res.string.backing_step_third to "3",
    Res.string.backing_step_fourth to "4",
    Res.string.backing_step_fifth to "5",
    Res.string.backing_step_sixth to "6",
    Res.string.backing_step_seventh to "7",
    Res.string.backing_step_octave to "8",
    Res.string.backing_step_chord to "x",
    Res.string.backing_step_held_chord to "~",
    Res.string.backing_step_hold to "-",
)

/** A strummed track names its whole chord a downstroke and draws its strokes as the song page draws a strum row. */
private val STRUMMED = MELODIC.take(9) + listOf(
    Res.string.backing_step_downstroke to "↓",
    Res.string.backing_step_upstroke to "↑",
    Res.string.backing_step_muted_stroke to "×",
) + MELODIC.drop(10)
