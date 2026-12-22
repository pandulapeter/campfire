/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope

/**
 * How dimmed a bar of a tab or a tune heard is, from 0 (not at all) to 1 (as a played line, [PLAYED_ALPHA]), where [lit]
 * are the bars its light shows with how lit each is ([GridBarLight.forEachLit]): played wherever a bar lit comes after
 * it, so the bars before the one heard dim as its light arrives, a repeat jumping back or a loop starting again brings
 * the bars after it back, and nothing is dimmed once the light has gone out.
 */
internal fun <T : Comparable<T>> playedDimmingOf(at: T, lit: List<Pair<T, Float>>): Float =
    lit.sumOf { (bar, alpha) -> if (bar > at) alpha.toDouble() else 0.0 }.toFloat().coerceIn(0f, 1f)

/**
 * How dimmed a piece of a line the backing hears is drawn inside the line (a bar of a grid line, a stretch of the words of
 * a line sung), from 0 to 1 as [playedDimmingOf] counts it: played once the line's light is past it ([litAfter], how lit
 * what comes after it on the line is), and, once the line itself is played ([isLinePlayed]), wherever its light has left
 * ([lit], how lit the piece itself is). The line fades as a whole over what the piece draws ([lineAlpha], how opaque it is
 * now), so this is only what the line's own fade leaves to dim: a piece already dimmed stays as it is while the line
 * around it fades to it, rather than coming back as the light goes out, and is never dimmed twice.
 */
internal fun playedDimmingWithin(isLinePlayed: Boolean, lineAlpha: Float, lit: Float, litAfter: Float): Float {
    val played = (if (isLinePlayed) 1f - lit else litAfter).coerceIn(0f, 1f)
    val alpha = minOf(1f - (1f - PLAYED_ALPHA) * played, lineAlpha)
    return ((1f - alpha / lineAlpha) / (1f - PLAYED_ALPHA)).coerceIn(0f, 1f)
}

/**
 * The stretches of a line of [length] characters sung over a grid that are played, as ranges of its characters with how
 * dimmed each is ([playedDimmingWithin]): [lit] are the places the play has reached on it (the character its chord heard
 * stands at, the line's end for a chord after its last word) with how lit each is, so the words before a place dim as its
 * light arrives. The stretches never overlap, and those not dimmed at all are left out.
 */
internal fun playedWordSpansOf(length: Int, lit: List<Pair<Int, Float>>, isLinePlayed: Boolean, lineAlpha: Float): List<Pair<IntRange, Float>> {
    val cuts = (listOf(0, length) + lit.map { (position, _) -> position.coerceIn(0, length) }).distinct().sorted()
    return cuts.zipWithNext().mapNotNull { (from, until) ->
        val dimming = playedDimmingWithin(
            isLinePlayed = isLinePlayed,
            lineAlpha = lineAlpha,
            lit = lit.sumOf { (position, alpha) -> if (position <= from) alpha.toDouble() else 0.0 }.toFloat(),
            litAfter = lit.sumOf { (position, alpha) -> if (position > from) alpha.toDouble() else 0.0 }.toFloat(),
        )
        if (dimming > 0f) (from until until) to dimming else null
    }
}

/** A stretch of a line of music, from [from] to [to], dimmed by [dimming] ([playedDimmingOf]). */
internal data class PlayedSpan(val from: Float, val to: Float, val dimming: Float)

/**
 * The stretches of a line of music from [lineStart] to [end] played as its light moves along it: [edges] are where each
 * bar lit starts on the line (past [end] where it is on a later line), with how lit it is. Each stretch is dimmed by the
 * lights after it ([playedDimmingOf]), and the stretches never overlap, so no part of the line is dimmed twice.
 *
 * @param start Where the line's first bar starts. What the line draws before it (a clef, its signatures) is played with
 *   that bar, so the first stretch reaches back to [lineStart], and a bar lit that starts no later than this is the
 *   first one, which dims nothing of its line.
 */
internal fun playedSpansOf(lineStart: Float, start: Float, end: Float, edges: List<Pair<Float, Float>>): List<PlayedSpan> {
    val after = edges.filter { (x, _) -> x > start }.sortedBy { (x, _) -> x }
    val spans = mutableListOf<PlayedSpan>()
    var from = lineStart
    after.forEachIndexed { index, (x, _) ->
        val to = x.coerceAtMost(end)
        val dimming = after.subList(index, after.size).sumOf { (_, alpha) -> alpha.toDouble() }.toFloat().coerceIn(0f, 1f)
        if (to > from && dimming > 0f) spans += PlayedSpan(from, to, dimming)
        from = maxOf(from, to)
    }
    return spans
}

/**
 * Draws [content], with each of [played] (a part of it and how dimmed it is, [playedDimmingOf]) faded to [PLAYED_ALPHA]
 * as far as it is dimmed: in a layer the size of [bounds], which must hold all of [content], erased there by the dimming,
 * so that the part is faded whatever is behind the section. Only while something is dimmed is there a layer.
 */
internal fun DrawScope.drawDimmingPlayed(bounds: Rect, played: List<Pair<Rect, Float>>, content: DrawScope.() -> Unit) =
    drawFading(bounds = bounds, faded = played.map { (rect, dimming) -> rect to dimming * (1f - PLAYED_ALPHA) }, content = content)

/** Draws [content] with each of [faded] taken off it as far as it says, from 0 to 1, in a layer as [drawDimmingPlayed] draws it. */
internal fun DrawScope.drawFading(bounds: Rect, faded: List<Pair<Rect, Float>>, content: DrawScope.() -> Unit) {
    val erased = faded.filter { (_, fading) -> fading > 0f }
    if (erased.isEmpty()) return content()
    drawContext.canvas.saveLayer(bounds, Paint())
    content()
    erased.forEach { (rect, fading) ->
        drawRect(color = Color.Black, topLeft = rect.topLeft, size = rect.size, alpha = fading, blendMode = BlendMode.DstOut)
    }
    drawContext.canvas.restore()
}
