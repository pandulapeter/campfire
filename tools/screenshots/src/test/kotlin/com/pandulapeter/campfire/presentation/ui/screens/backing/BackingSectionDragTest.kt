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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_reorder_sections
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.backing.BuiltInBackingStyles
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A chart's section dragged by its handle on a phone: held near the page's top, the page scrolls under it to its top and
 * the section stays under the finger, so the last section is dropped first in one drag, which one Undo takes back.
 */
internal class BackingSectionDragTest {

    @Test
    fun `a section held at the page’s top scrolls the page under the finger and drops first in one edit`() = runAppTest(
        extraPreferences = mapOf("backingDraft" to JsonPrimitive(sixSectionsDraft())),
    ) {
        openBacking()
        val names = SECTION_NAMES
        val lastHead = head(names.last())
        onNode(lastHead).performScrollTo()
        waitForIdle()
        val handle = onAllNodes(hasContentDescription(string(Res.string.backing_reorder_sections)))[names.lastIndex].getBoundsInRoot()
        val grab = Offset(px((handle.left + handle.right) / 2), px((handle.top + handle.bottom) / 2))
        // Just under the pinned controls, whose lowest is the time signature's pill: within the page's top zone.
        val pill = onAllNodes(hasText("4/4") and hasClickAction())[0].getBoundsInRoot()
        val held = Offset(grab.x, px(pill.bottom + 4.dp))
        fun assertUnderPointer() {
            val bounds = onNode(lastHead).getBoundsInRoot()
            assertTrue(held.y in px(bounds.top)..px(bounds.bottom), "The lifted section is not under the pointer: $bounds, ${held.y}.")
        }

        mainClock.autoAdvance = false
        try {
            onRoot().performTouchInput {
                down(grab)
                moveTo(grab + Offset(0f, -viewConfiguration.touchSlop * 2))
                moveTo(held)
            }
            repeat(10) { mainClock.advanceTimeByFrame() }
            assertUnderPointer()
            val first = head(names.first())
            var lastTop = Float.NaN
            var stillFrames = 0
            repeat(MAX_FRAMES) {
                if (stillFrames < STILL_FRAMES) {
                    mainClock.advanceTimeByFrame()
                    val top = topOf(first)
                    stillFrames = if (top == lastTop) stillFrames + 1 else 0
                    lastTop = top
                }
            }
            assertTrue(stillFrames >= STILL_FRAMES, "The page never came to rest at its top.")
            assertUnderPointer()
            // With the page at its top the held section is above the first one, whose place it takes on the drop.
            assertTrue(topOf(first) > held.y, "The first section is not under the held one.")
            onRoot().performTouchInput { up() }
        } finally {
            mainClock.autoAdvance = true
        }
        waitForIdle()

        val moved = listOf(names.last()) + names.dropLast(1)
        assertEquals(moved, headsOnScreen(names))
        waitForLibrary { draft()?.let { labelsIn(it, names) } == moved }

        tap(hasContentDescription(string(Res.string.song_editor_undo)) and hasClickAction())
        waitForLibrary { draft()?.let { labelsIn(it, names) } == names }
        assertEquals(names, headsOnScreen(names))
    }

    /** A section's name on the lane, the node its long press lifts and its click opens the sheet from. */
    private fun head(name: String): SemanticsMatcher = hasText(name) and hasClickAction()

    /** The sections' names in the order they are drawn, top to bottom. */
    private fun AppTestScope.headsOnScreen(names: List<String>) =
        names.sortedBy { topOf(hasText(it) and isHeading(), useUnmergedTree = true) }

    /** Where [matcher]'s node starts in the root, in pixels, unclipped: a node scrolled off the page keeps its place. */
    private fun AppTestScope.topOf(matcher: SemanticsMatcher, useUnmergedTree: Boolean = false) =
        onAllNodes(matcher, useUnmergedTree)[0].fetchSemanticsNode().positionInRoot.y

    /** The section names in the order the draft writes their grids. */
    private fun labelsIn(draft: String, names: List<String>) = names.sortedBy { draft.indexOf("label=\"$it\"") }

    private fun AppTestScope.px(value: Dp) = with(density) { value.toPx() }

    private fun AppTestScope.draft() = storedPreferences()["backingDraft"]?.jsonPrimitive?.contentOrNull

    /** A draft of six sections of four bars each, named [SECTION_NAMES], playing the first built-in style. */
    private fun sixSectionsDraft(): String {
        val grids = SECTION_NAMES.joinToString(separator = "\n") { name ->
            "{start_of_grid: label=\"$name\"}\n| G . . . | C . . . | D . . . | G . . . |\n{end_of_grid}\n"
        }
        val style = runBlocking { BuiltInBackingStyles.read(BuiltInBackingStyles.ids.first()) }
        return BackingDraftText.withStyle("{key: G}\n{tempo: 120}\n{time: 4/4}\n\n$grids", checkNotNull(style))
    }
}

/** The sections' names, kinds' names as a chart is usually labelled. */
private val SECTION_NAMES = listOf("Intro", "Verse", "Chorus", "Bridge", "Solo", "Outro")

/** How many frames the page is given to scroll from the last section to the top. */
private const val MAX_FRAMES = 600

/** How many frames in a row the first section stands still once the page is at its top. */
private const val STILL_FRAMES = 5
