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
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.AccompanimentTrack
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_track
import com.pandulapeter.campfire.presentation.resources.backing_kick
import com.pandulapeter.campfire.presentation.resources.backing_pattern_bars
import com.pandulapeter.campfire.presentation.resources.backing_pattern_more_bars
import com.pandulapeter.campfire.presentation.resources.backing_step_choice
import com.pandulapeter.campfire.presentation.resources.backing_step_upstroke
import com.pandulapeter.campfire.presentation.resources.backing_steps_per_beat
import com.pandulapeter.campfire.presentation.resources.backing_swing_more
import com.pandulapeter.campfire.presentation.resources.backing_track_fill
import com.pandulapeter.campfire.presentation.resources.backing_track_fill_switch
import com.pandulapeter.campfire.presentation.resources.backing_track_mute
import com.pandulapeter.campfire.presentation.resources.backing_track_muted
import com.pandulapeter.campfire.presentation.resources.setlists_move_down
import com.pandulapeter.campfire.presentation.resources.backing_track_step
import com.pandulapeter.campfire.presentation.resources.instrument_guitar
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Step 10's feel on the Backing screen: a fill switched on in a track's sheet plays in each section's last bar, the swing
 * stepper moves only the off-beats, and a strummed track's cell picks an upstroke from its dropdown; at a large text size
 * the style's pills and the step grid's footer wrap rather than cutting a pill short.
 */
internal class BackingFeelTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a fill switched on plays in the last bar before each section changes`() = runAppTest(
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to DRAFT),
    ) {
        openBacking()
        val kick = string(Res.string.backing_kick)
        openTrackSheet(kick)
        // The switch is the sheet's last row, below a phone's window until the sheet scrolls to it.
        tap(hasText(string(Res.string.backing_track_fill_switch)) and isToggleable() and inSheet)
        waitForLibrary { storedStyle()?.tracks?.getOrNull(1)?.isFill == true }
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(trackHead(text(Res.string.backing_track_fill, kick))).fetchSemanticsNodes().isNotEmpty() }

        val (kickTrack, fillTrack) = playedAccompaniment().tracks
        // Two sections of two bars: the kick's last bar of each is the fill's, which starts as a copy of the kick's bar.
        assertEquals(listOf(0, 0, 2, 2), kickTrack.bars())
        assertEquals(listOf(1, 1, 3, 3), fillTrack.bars())
    }

    @Test
    fun `a track moved in its sheet keeps its mute and can be moved again`() = runAppTest(
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to DRAFT),
    ) {
        openBacking()
        val kick = string(Res.string.backing_kick)
        openTrackSheet(kick)
        tap(hasText(string(Res.string.backing_track_mute)) and isToggleable() and inSheet)
        val down = hasText(string(Res.string.setlists_move_down)) and hasClickAction() and inSheet
        tap(down)
        waitForLibrary { storedStyle()?.tracks?.map { it.instrument } == listOf("hat", "kick", "guitar") }
        tap(down)
        waitForLibrary { storedStyle()?.tracks?.map { it.instrument } == listOf("hat", "guitar", "kick") }
        onNode(down).assertIsNotEnabled()
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val muted = string(Res.string.backing_track_muted)
        assertEquals(muted, onNode(trackHead(kick)).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
    }

    @Test
    fun `swing moves only the off-beats`() = runAppTest(
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to DRAFT),
    ) {
        openBacking()
        val more = hasContentDescription(string(Res.string.backing_swing_more)) and hasClickAction()
        onNode(more).performScrollTo()
        repeat(10) { tap(more) }
        waitForLibrary { storedStyle()?.swing == 100 }
        assertTrue(storedBackingDraft()!!.contains("swing=\"1\""), "The swing was not written as its share.")

        val hat = playedAccompaniment().tracks[1]
        val beat = Accompaniment.TICKS_PER_BEAT
        hat.hits.forEachIndexed { index, hit ->
            val eighth = index % 8
            val straight = index / 8 * 4 * beat + eighth * beat / 2
            val expected = if (eighth % 2 == 0) straight else straight + beat / 6
            assertTrue(hit.tick - expected in 0..HUMANIZING_TICKS, "The hat's step ${index + 1} is at ${hit.tick}, not $expected.")
        }
    }

    @Test
    fun `a strummed track’s cell picks an upstroke from its dropdown, for that step alone`() = runAppTest(
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to DRAFT),
    ) {
        openBacking()
        val step = hasContentDescription(text(Res.string.backing_track_step, string(Res.string.instrument_guitar), "2")) and hasClickAction()
        onNode(step).performScrollTo()
        onNode(step).performTouchInput { longClick() }
        val upstroke = string(Res.string.backing_step_upstroke)
        tap(hasText(string(Res.string.backing_step_choice, upstroke, "↑")) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onNode(step).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription) == upstroke }
        waitForLibrary { storedBackingDraft()?.contains("guitar: x u x . x . x .") == true }
        // The list's pick was that step's alone: a tap writes the guitar's own current value, a downstroke.
        val fourth = hasContentDescription(text(Res.string.backing_track_step, string(Res.string.instrument_guitar), "4")) and hasClickAction()
        onNode(fourth).performTouchInput { click() }
        waitForLibrary { storedBackingDraft()?.contains("guitar: x u x x x . x .") == true }
    }

    @Test
    fun `at a large text size the style pill wraps whole beside the swing rather than being cut short`() = runAppTest(
        appearance = TestAppearance(textScale = 1.5f),
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to DRAFT.replace(STYLE, BOOM_CHUCK)),
    ) {
        openBacking()
        val more = hasContentDescription(string(Res.string.backing_swing_more)) and hasClickAction()
        onNode(more).performScrollTo().assertIsDisplayed()
        assertFullyShown(BOOM_CHUCK)
    }

    @Test
    fun `the step grid’s footer pills wrap whole after Add track in German at twice the text size`() = runAppTest(
        appearance = TestAppearance(language = AppLanguage.GERMAN, textScale = 2f),
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to SIXTEENTHS_DRAFT),
    ) {
        openBacking()
        val addTrack = onNode(hasText(string(Res.string.backing_add_track)) and hasClickAction()).performScrollTo().getBoundsInRoot()
        val label = string(Res.string.backing_steps_per_beat)
        val pill = onNode(SemanticsMatcher("opens $label") { it.config.getOrNull(SemanticsActions.OnClick)?.label == label })
        val more = onNode(hasContentDescription(string(Res.string.backing_pattern_more_bars)) and hasClickAction())
        listOf(pill, more).forEach { node ->
            val bounds = node.performScrollTo().getBoundsInRoot()
            assertTrue(bounds.top >= addTrack.bottom || bounds.left >= addTrack.right, "A footer pill stands before Add track.")
        }
        assertFullyShown(pill.fetchSemanticsNode().config[SemanticsProperties.Text].first().text)
        assertFullyShown(pluralString(Res.plurals.backing_pattern_bars, 1))
    }

    /** Asserts that every text node reading [text] is drawn whole on one line, neither ellipsized nor cut. */
    private fun AppTestScope.assertFullyShown(text: String) {
        val nodes = onAllNodes(hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            .fetchSemanticsNodes()
        assertTrue(nodes.isNotEmpty(), "No text reads $text.")
        nodes.forEach { node ->
            val layouts = mutableListOf<TextLayoutResult>()
            assertTrue(node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) == true)
            val layout = layouts.single()
            // The layout's own width is the field it may take, so the text's whole width is compared with the node's.
            val isWhole = layout.lineCount == 1 && !layout.isLineEllipsized(0) && layout.multiParagraph.intrinsics.maxIntrinsicWidth <= node.size.width + 1
            assertTrue(isWhole, "$text is cut short.")
        }
    }

    private fun AppTestScope.storedStyle() = storedBackingDraft()?.let { ChordProBacking.styleIn(it, STYLE) }

    /** Starts the draft and waits for the accompaniment the engine was handed. */
    private fun AppTestScope.playedAccompaniment(): Accompaniment {
        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        return (metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment!!
    }

    /** The loop's bar of each of the track's hits, in 4/4. */
    private fun AccompanimentTrack.bars() = hits.map { it.tick / (4 * Accompaniment.TICKS_PER_BEAT) }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val HUMANIZING_TICKS = 10
        const val STYLE = "Feel"
        const val BOOM_CHUCK = "Boom-chuck"
        val SIXTEENTHS_DRAFT = listOf(
            "{time: 4/4}",
            "{x_campfire_style: Sixteenths}",
            "{x_campfire_start_of_style: label=\"Sixteenths\" time=\"4/4\"}",
            "{x_campfire_track: hat: x x x x x x x x x x x x x x x x}",
            "{x_campfire_end_of_style}",
            "{start_of_grid: Verse}",
            "| G . . . | C . . . |",
            "{end_of_grid}",
        ).joinToString("\n", postfix = "\n")
        val DRAFT = listOf(
            "{key: G}",
            "{tempo: 120}",
            "{time: 4/4}",
            "{x_campfire_style: $STYLE}",
            "{x_campfire_start_of_style: label=\"$STYLE\" time=\"4/4\"}",
            "{x_campfire_track: kick:   x . . . x . . .}",
            "{x_campfire_track: hat:    x x x x x x x x}",
            "{x_campfire_track: guitar: x . x . x . x .}",
            "{x_campfire_end_of_style}",
            "{start_of_grid: Verse}",
            "| G . . . | C . . . |",
            "{end_of_grid}",
            "{start_of_grid: Chorus}",
            "| D . . . | G . . . |",
            "{end_of_grid}",
        ).joinToString("\n", postfix = "\n")
    }
}
