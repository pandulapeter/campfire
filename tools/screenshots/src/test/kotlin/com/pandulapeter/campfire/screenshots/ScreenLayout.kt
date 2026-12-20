/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize

/** This node and its parents, nearest first. */
internal fun SemanticsNode.ancestry() = generateSequence(this) { it.parent }.toList()

/**
 * The texts and icons inside this node that have a size and say something, each the innermost node saying it, less what
 * is inside a node [skips] picks. A label measured and never placed is left out, as are a sheet's scrim, which stands
 * behind it all, and a part cleared of semantics with what it holds: a stepper's room for its
 * widest value is measured and never drawn, and its drawn value is silent over the field that says the same.
 */
internal fun SemanticsNode.leaves(skips: (SemanticsNode) -> Boolean = { false }): List<SemanticsNode> =
    children.filterNot { !it.layoutInfo.isPlaced || it.config.isClearingSemantics || it.label() == SCRIM || skips(it) }.flatMap { child ->
        child.leaves(skips).ifEmpty { listOfNotNull(child.takeIf { it.boundsInRoot.isVisible && it.label().isNotEmpty() }) }
    }

/** What this node says, its text or else its description. */
internal fun SemanticsNode.label() = config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }
    ?: config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty()

/**
 * Every two of [nodes] drawn over one another, and every one drawn past a window of [windowSize], a line each. What
 * scrolls up and down is only held against what scrolls with it, since a list runs on under the bars around it.
 */
internal fun misplaced(nodes: List<SemanticsNode>, windowSize: IntSize): List<String> {
    val window = Rect(Offset.Zero, windowSize.toSize()).inflate(ROUNDING)
    val problems = mutableListOf<String>()
    val scrolls = nodes.associateWith { node -> node.ancestry().firstOrNull { SemanticsProperties.VerticalScrollAxisRange in it.config }?.id }
    nodes.forEachIndexed { index, node ->
        nodes.drop(index + 1).filter { scrolls[it] == scrolls[node] && it.boundsInRoot.overlaps(node.boundsInRoot, by = SHARED_BORDER) }.forEach { other ->
            problems += "\"${node.label()}\" (${node.boundsInRoot}) and \"${other.label()}\" (${other.boundsInRoot}) overlap."
        }
        // What scrolls may start or end outside the window, where a reader scrolls it into view.
        val bounds = node.layoutInfo.coordinates.let { it.findRootCoordinates().localBoundingBoxOf(it, clipBounds = false) }
        val isScrolled = node.ancestry().any { SemanticsActions.ScrollBy in it.config }
        if (!isScrolled && !window.holds(bounds)) problems += "\"${node.label()}\" ($bounds) reaches out of the window."
    }
    return problems
}

/** Every text of [nodes] broken in the middle of a word, or cut short where nothing (an ellipsis) says that it is, a line each. */
internal fun cutTexts(nodes: List<SemanticsNode>) = nodes.filter { SemanticsActions.GetTextLayoutResult in it.config }.mapNotNull { node ->
    val layout = node.textLayout
    when {
        layout.breaksAWord -> "\"${node.label()}\" is broken in the middle of a word."
        layout.layoutInput.overflow != TextOverflow.Ellipsis && !layout.fitsItsRoom -> "\"${node.label()}\" is cut short."
        else -> null
    }
}

private fun Rect.holds(other: Rect) = other.left >= left && other.top >= top && other.right <= right && other.bottom <= bottom

private val Rect.isVisible get() = width > 0f && height > 0f

/** Whether this and [other] share more than the half a dp a layout rounds by in both directions. */
internal fun Rect.overlapsBeyondRounding(other: Rect) = overlaps(other, by = ROUNDING)

private fun Rect.overlaps(other: Rect, by: Float) = minOf(right, other.right) - maxOf(left, other.left) > by && minOf(bottom, other.bottom) - maxOf(top, other.top) > by

private const val ROUNDING = 0.5f

/** The segments of a choice share the border between them, a dp and what they round by. */
private const val SHARED_BORDER = 2f

/** Material's own description of a sheet's scrim, in every language of the app's. */
private const val SCRIM = "Close sheet"
