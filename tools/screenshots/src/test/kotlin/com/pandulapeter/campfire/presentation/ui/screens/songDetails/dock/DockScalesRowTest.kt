/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyChild
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.instrument_guitar
import com.pandulapeter.campfire.presentation.resources.settings_preferences
import com.pandulapeter.campfire.presentation.resources.settings_scale_suggestions
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.unclippedBounds
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Where the scale suggestions stand beside the dock's controls, the diagrams off: in one row with the instrument card,
 * the tempo chip, or both where a window has the room for a few of them, on a row of their own on a phone; and a switch
 * bringing them staged once, straight to where they go.
 */
@OptIn(ExperimentalTestApi::class)
internal class DockScalesRowTest {

    @Test
    fun `the scale chips share the tempo chip’s row in a window with room for a few and not on a phone`() = runAppTest(
        extraPreferences = WITHOUT_DIAGRAMS + ("isDockTunerEnabled" to JsonPrimitive(false)),
    ) {
        openSong()
        waitForIdle()
        assertScalesOwnRow()
        resizeWindow(WIDE_WINDOW.width, WIDE_WINDOW.height)
        waitForIdle()
        val tempoChip = tempoChip()
        assertScalesBeside(tempoChip)
        assertTrue(tempoChip.right > WIDE_WINDOW.width.value - ROW_END_ROOM, "The tempo chip at $tempoChip does not end the row.")
    }

    @Test
    fun `the scale chips share the row of the instrument card and the tempo chip in a window with room for a few`() = runAppTest(
        window = WIDE_WINDOW,
        extraPreferences = WITHOUT_DIAGRAMS,
    ) {
        openSong()
        waitForIdle()
        assertScalesBeside(tempoChip())
        assertScalesAfterCard()
    }

    @Test
    fun `the scale chips share the instrument card’s row in a window with room for a few`() = runAppTest(
        window = WIDE_WINDOW,
        extraPreferences = WITHOUT_DIAGRAMS + ("isDockMetronomeEnabled" to JsonPrimitive(false)),
    ) {
        openSong()
        waitForIdle()
        assertScalesAfterCard()
    }

    @Test
    fun `turning Scale suggestions on stages once, straight to where the chips go`() = runAppTest(
        extraPreferences = mapOf("areChordDiagramsEnabled" to JsonPrimitive(false), "areScaleSuggestionsEnabled" to JsonPrimitive(false)),
    ) {
        openSong()
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.settings_preferences)) and hasClickAction())
        val switch = hasText(string(Res.string.settings_scale_suggestions))
        onNode(switch).performScrollTo()
        waitForIdle()
        mainClock.autoAdvance = false
        onNode(switch).performTouchInput { click() }
        var dockTop = dockTop()
        repeat(SWITCH_FRAMES) { frame ->
            mainClock.advanceTimeByFrame()
            val tempoChip = tempoChip()
            scaleItems().forEach { item ->
                val centre = item.unclippedBounds().center.y
                assertTrue(
                    centre < tempoChip.top || centre > tempoChip.bottom,
                    "On frame $frame a scale chip at ${item.unclippedBounds()} stands in the row of the tempo chip at $tempoChip.",
                )
            }
            val top = dockTop()
            assertTrue(abs(top - dockTop) <= MAX_DOCK_STEP, "On frame $frame the dock's top jumped from $dockTop to $top.")
            dockTop = top
        }
        mainClock.autoAdvance = true
        waitForIdle()
        assertScalesOwnRow()
    }

    private fun AppTestScope.assertScalesBeside(control: Rect) {
        val chips = scaleItems().first().unclippedBounds()
        assertTrue(chips.center.y in control.top..control.bottom, "The scale chips at $chips do not share the row of the control at $control.")
    }

    private fun AppTestScope.assertScalesAfterCard() {
        val card = onNode(hasText(string(Res.string.instrument_guitar)) and hasClickAction()).fetchSemanticsNode().boundsInRoot
        assertScalesBeside(card)
        val chips = scaleItems().first().unclippedBounds()
        assertTrue(chips.left >= card.right, "The scale chips at $chips do not follow the instrument card at $card.")
    }

    private fun AppTestScope.assertScalesOwnRow() {
        val tempoChip = tempoChip()
        val chips = scaleItems().first().unclippedBounds()
        assertTrue(chips.center.y < tempoChip.top, "The scale chips at $chips do not stand on a row of their own over the tempo chip at $tempoChip.")
    }

    /** The titles and chips of the dock's row of scale suggestions, the one row scrolling sideways with a title in it. */
    private fun AppTestScope.scaleItems(): List<SemanticsNode> = onAllNodes(SCALE_ROW).fetchSemanticsNodes().firstOrNull()?.children.orEmpty()

    /** Where the song's pages end, which is where the dock under them starts. */
    private fun AppTestScope.dockTop() = onNode(SONG_PAGER).fetchSemanticsNode().boundsInRoot.bottom
}

private val WITHOUT_DIAGRAMS = mapOf("areChordDiagramsEnabled" to JsonPrimitive(false))

/** The desktop's default window. */
private val WIDE_WINDOW = TestWindow(width = 800.dp, height = 600.dp)

/** More than the padding after what ends the row. */
private const val ROW_END_ROOM = 16f

private val SCALE_ROW = SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange) and hasAnyChild(isHeading())

private val SONG_PAGER = SemanticsMatcher.keyIsDefined(SemanticsProperties.CollectionInfo) and
    SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange) and
    hasAnyDescendant(hasText(FIRST_LINE, substring = true))

/** The words House of the Rising Sun starts with, a comment over its picking pattern. */
private const val FIRST_LINE = "Pick the strings one at a time"

/** About a second of frames, more than a switch's staged change takes. */
private const val SWITCH_FRAMES = 60

/** The most the dock's top may move in a frame while it glides: a row arriving at once moves it by a whole row. */
private const val MAX_DOCK_STEP = 16f
