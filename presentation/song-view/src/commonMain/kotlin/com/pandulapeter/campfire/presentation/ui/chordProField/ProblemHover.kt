/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.areAnyPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import com.pandulapeter.campfire.presentation.ui.components.HoverTooltip
import kotlin.math.roundToInt

/**
 * The problem a mouse rests on in the field ([hovered]), and the one the caret was moved into ([atCaret], `followCaretProblem`),
 * which is a finger's way to the same reason: the mouse's wins while both are there.
 */
internal class ProblemHover {
    /** Where a mouse with no button held lies over the text, in the text layout's pixels. */
    var mouse by mutableStateOf<Offset?>(null)
    var hovered by mutableStateOf<HoveredProblem?>(null)
    var atCaret by mutableStateOf<HoveredProblem?>(null)
}

/** A problem a mouse rests on or the caret is in: why it is one, and where it is drawn on that line, in the text layout's pixels. */
internal data class HoveredProblem(
    val reason: FieldProblem.Reason,
    val bounds: Rect,
)

/**
 * Follows a mouse over the text, on the main pass and never consuming, so that the field still places the caret and
 * selects under it: [hover] knows its place while no button is held, and none once one is pressed or the pointer leaves
 * ([NameHoveredProblem]). Placed where its coordinates are the text layout's, inside the field's margins. A finger never
 * hovers: on a touch screen the reason is shown where the caret is placed instead (`followCaretProblem`).
 */
internal fun Modifier.problemHover(hover: ProblemHover) = pointerInput(hover) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            val change = event.changes.firstOrNull() ?: continue
            if (change.type != PointerType.Mouse) continue
            hover.mouse = when (event.type) {
                PointerEventType.Enter, PointerEventType.Move -> change.position.takeUnless { event.buttons.areAnyPressed }
                else -> null
            }
        }
    }
}

/**
 * Names the problem under the mouse in [hover] (its `hovered`), as the mouse moves and as the [problems] change under one
 * lying still: they are found a moment after the text is opened or typed in.
 */
@Composable
internal fun NameHoveredProblem(
    hover: ProblemHover,
    problems: () -> List<FieldProblem>,
    layout: () -> TextLayoutResult?,
) {
    val currentProblems by rememberUpdatedState(problems)
    val currentLayout by rememberUpdatedState(layout)
    LaunchedEffect(hover) {
        snapshotFlow { hover.mouse?.let { it to currentProblems() } }.collect { resting ->
            hover.hovered = resting?.let { (position, found) -> currentLayout()?.let { problemAt(position, it, found) } }
        }
    }
}

/**
 * The problem whose character [position] is over in [layout], with its part on that line, or null: the character
 * itself has to be under the pointer, not merely the nearest one to the right of a short line.
 */
private fun problemAt(position: Offset, layout: TextLayoutResult, problems: List<FieldProblem>): HoveredProblem? {
    if (problems.isEmpty()) return null
    val length = layout.layoutInput.text.length
    val nearest = layout.getOffsetForPosition(position)
    val character = listOf(nearest, nearest - 1).firstOrNull { it in 0 until length && layout.getBoundingBox(it).contains(position) } ?: return null
    val problem = problems.firstOrNull { character in it.range } ?: return null
    return problemShownAt(problem, character, layout)
}

/** [problem] with its part on the line of [character], one of its own, as [layout] draws it. */
internal fun problemShownAt(problem: FieldProblem, character: Int, layout: TextLayoutResult): HoveredProblem {
    val length = layout.layoutInput.text.length
    val line = layout.getLineForOffset(character)
    val first = maxOf(problem.range.first, layout.getLineStart(line))
    val last = minOf(problem.range.last, layout.getLineEnd(line, visibleEnd = true) - 1, length - 1)
    return HoveredProblem(reason = problem.reason, bounds = layout.getBoundingBox(first).spanning(layout.getBoundingBox(last)))
}

/** The smallest rectangle holding both: the two ends of a stretch of one line, whichever direction it runs in. */
private fun Rect.spanning(other: Rect) = Rect(minOf(left, other.left), minOf(top, other.top), maxOf(right, other.right), maxOf(bottom, other.bottom))

/**
 * [hover]'s reason in a tooltip over the hovered part of its line, or the caret's, in a box whose coordinates are the
 * text layout's. Measured on its own, never as large as that box: a long text is larger than the fixed size Compose can
 * hand a child.
 */
@Composable
internal fun BoxScope.ProblemTooltip(hover: ProblemHover) {
    val hovered = hover.hovered ?: hover.atCaret ?: return
    val size = with(LocalDensity.current) { hovered.bounds.size.toDpSize() }
    HoverTooltip(
        // Absolute, as the layout's pixels are from the left whatever direction the field is laid out in.
        modifier = Modifier
            .align(AbsoluteAlignment.TopLeft)
            .layout { measurable, constraints ->
                val placeable = measurable.measure(Constraints())
                // The smallest size allowed is the pane's, handed on to the field: one smaller still would be centred in it.
                layout(constraints.minWidth, constraints.minHeight) {
                    placeable.place(hovered.bounds.left.roundToInt(), hovered.bounds.top.roundToInt())
                }
            }
            .requiredSize(size),
        label = hovered.reason.text(),
    )
}
