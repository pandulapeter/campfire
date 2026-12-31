/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.campfire.screenshots.AppTestScope

/**
 * The scroll the song on screen is read in, whichever way its layout moves: down the screen, or across it where it is
 * turned a column at a time. The pager around it is wider than it and the dock's rows hold no piece of a song this tall.
 */
@OptIn(ExperimentalTestApi::class)
internal fun AppTestScope.songScroll(): SemanticsNode? = onAllNodes(isScrolled, useUnmergedTree = true).fetchSemanticsNodes()
    .filter { node -> node.boundsInRoot.let { it.height > 0f && it.width > 0f } && songPieces(node, 0f).any { it.bounds.overlaps(node.boundsInRoot) } }
    .let { holding ->
        val tallest = holding.maxOfOrNull { it.boundsInRoot.height } ?: return null
        holding.last { it.boundsInRoot.height >= tallest - 1f }
    }

/**
 * Reads the song from where it stands to its end with the pedal alone and answers what could not be read, a line each: a
 * piece of it never whole on screen, or never row by row where it is taller than the screen. A cheaper question than
 * `PedalCoverageTest`'s, which also asks the pixels what the edge fades and the step buttons cover.
 */
@OptIn(ExperimentalTestApi::class)
internal fun AppTestScope.unreadWithPedal(): List<String> {
    val seen = mutableMapOf<Pair<String, Int>, MutableList<ClosedFloatingPointRange<Float>>>()
    val heights = mutableMapOf<Pair<String, Int>, Float>()
    repeat(MAX_PRESSES) {
        val node = songScroll() ?: return listOf("The song is gone.")
        val screen = node.boundsInRoot
        songPieces(node, 0f).forEach { piece ->
            heights[piece.key] = piece.bounds.height
            val spans = seen.getOrPut(piece.key) { mutableListOf() }
            val isWhollyAcross = piece.bounds.left >= screen.left - ROUNDING && piece.bounds.right <= screen.right + ROUNDING
            if (isWhollyAcross && piece.bounds.overlaps(screen)) {
                spans += maxOf(0f, screen.top - piece.bounds.top)..minOf(piece.bounds.bottom, screen.bottom) - piece.bounds.top
            }
        }
        val range = checkNotNull(node.scrollRange())
        val scroll = range.value()
        if (scroll < range.maxValue() - ROUNDING) {
            onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            waitForIdle()
        }
        // Standing still, or back at the top of a setlist's next song, the song has been read: the scroll itself may have
        // a little of the page's padding left to go.
        if ((songScroll()?.scrollRange()?.value() ?: 0f) <= scroll) {
            return heights.filter { (key, height) -> seen.getValue(key).reach() < height - ROUNDING }.map { (key, _) -> "\"${key.first}\" (${key.second}) is never whole on screen." }
        }
    }
    return listOf("The song has not ended after $MAX_PRESSES presses.")
}

internal fun SemanticsNode.scrollRange(): ScrollAxisRange? =
    config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) ?: config.getOrNull(SemanticsProperties.HorizontalScrollAxisRange)

/** How far down from its top something was seen without a gap in these spans of it. */
private fun List<ClosedFloatingPointRange<Float>>.reach() =
    sortedBy { it.start }.fold(0f) { reached, span -> if (span.start <= reached + ROUNDING) maxOf(reached, span.endInclusive) else reached }

private val isScrolled = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) or
    SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange)

/** The longest song at the largest text takes about 600 on a phone. */
private const val MAX_PRESSES = 1000
private const val ROUNDING = 0.5f
