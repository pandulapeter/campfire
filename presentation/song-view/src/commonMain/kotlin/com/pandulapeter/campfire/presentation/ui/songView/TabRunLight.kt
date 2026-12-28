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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.drawText
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.tabs.TabDrawnBar
import com.pandulapeter.campfire.chordpro.tabs.TabDrawnBars

/**
 * What one drawn run of a tab lights of its backing: the tab's [light], the index of the run's first system among the
 * tab's ([firstSystem]), and the run's bars as drawn ([bars]), the heard bar *k* of a system being the drawn bar *k*.
 */
internal class TabRunLight(val light: TabMomentLight, private val firstSystem: Int, private val bars: List<TabDrawnBar>) {

    /**
     * Where each system's bars start among [bars], and where the last ends: [barOf] runs for every bar lit on every frame,
     * and a wide system holds thousands of bars.
     */
    private val systemStarts = IntArray((bars.lastOrNull()?.system ?: -1) + 2).also { starts ->
        var index = 0
        for (system in starts.indices) {
            while (index < bars.size && bars[index].system < system) index++
            starts[system] = index
        }
    }

    /** The drawn bar [lit] names, or null where it is another run's. */
    fun barOf(lit: TabLitBar): TabDrawnBar? {
        val system = lit.system - firstSystem
        if (system !in 0 until systemStarts.lastIndex) return null
        return bars.getOrNull(systemStarts[system] + lit.bar)?.takeIf { lit.bar >= 0 && it.system == system }
    }

    /** The run's bars with how dimmed each is as played ([playedDimmingOf]), those not dimmed at all left out. */
    fun playedBars(): List<Pair<TabDrawnBar, Float>> {
        val lit = mutableListOf<Pair<TabLitBar, Float>>()
        light.bar.forEachLit { bar, alpha -> lit += bar to alpha }
        if (lit.isEmpty()) return emptyList()
        return bars.mapNotNull { bar -> playedDimmingOf(TabLitBar(bar.system + firstSystem, bar.bar), lit).takeIf { it > 0f }?.let { bar to it } }
    }
}

/**
 * The [TabRunLight] of [run], drawn as [lines], where the page follows a backing ([LocalBackingFollower]); null elsewhere,
 * and until the page has placed its tabs.
 */
@Composable
internal fun rememberTabRunLight(run: List<ChordProLine>, lines: List<String>): TabRunLight? {
    val follower = LocalBackingFollower.current ?: return null
    val environment = (run.firstOrNull() as? ChordProLine.Tab)?.environment ?: return null
    val firstSystem = follower.tabPlaces?.firstSystems?.get(run) ?: return null
    return remember(follower, environment, firstSystem, lines) { TabRunLight(follower.tabLightOf(environment), firstSystem, TabDrawnBars.of(lines)) }
}

/** The bar [light] lights in [row], drawn from [top], from bar line to bar line behind its strings. */
internal fun DrawScope.drawLitBar(row: TabRow, top: Float, columnWidth: Float, light: TabRunLight, color: Color) {
    if (row.source.isEmpty()) return
    light.light.bar.forEachLit { lit, alpha ->
        val box = light.barOf(lit)?.let { tabLitBoxOf(row.source, it) } ?: return@forEachLit
        val tops = row.lines.runningFold(top) { lineTop, line -> lineTop + line.height }
        drawRoundRect(
            color = color,
            topLeft = Offset((box.fromColumn - HALF_COLUMN) * columnWidth, tops[box.fromLine]),
            size = Size((box.toColumn - box.fromColumn + 2 * HALF_COLUMN) * columnWidth, tops[box.toLine + 1] - tops[box.fromLine]),
            cornerRadius = CornerRadius(columnWidth * CORNER_PER_COLUMN),
            alpha = alpha,
        )
    }
}

/**
 * Draws [content], the row [row] drawn from [top], with the bars of it [played] ([TabRunLight.playedBars]) dimmed, each
 * from bar line to bar line as its light is ([drawLitBar]), so that two bars side by side dim their bar line half each,
 * and the row's first from the row's start ([tabPlayedBoxesOf]).
 */
internal fun DrawScope.drawDimmingPlayedBars(row: TabRow, top: Float, columnWidth: Float, played: List<Pair<TabDrawnBar, Float>>, content: DrawScope.() -> Unit) {
    if (row.source.isEmpty() || played.isEmpty()) return content()
    val tops = row.lines.runningFold(top) { lineTop, line -> lineTop + line.height }
    val boxes = tabPlayedBoxesOf(row.source, played).map { (box, dimming) ->
        Rect(
            left = (box.fromColumn - HALF_COLUMN) * columnWidth,
            top = tops[box.fromLine],
            right = (box.toColumn + HALF_COLUMN) * columnWidth,
            bottom = tops[box.toLine + 1],
        ) to dimming
    }
    // The row's text may reach a little past its staff, so the layer is as wide as the block on either side of it.
    drawDimmingPlayed(bounds = Rect(-size.width, top, 2 * size.width, tops.last()), played = boxes, content = content)
}

/** The frets of the moment [light] lights in [row], drawn from [top] over their own text in [color]. */
internal fun DrawScope.drawLitFrets(row: TabRow, top: Float, light: TabRunLight, color: Color) {
    if (row.source.isEmpty()) return
    light.light.moment.forEachLit { lit, alpha ->
        val bar = light.barOf(lit.bar)?.takeIf { it.moments.size == lit.count } ?: return@forEachLit
        val tops = row.lines.runningFold(top) { lineTop, line -> lineTop + line.height }
        lit.moments.flatMap { tabLitFretsOf(row.source, bar, it) }.forEach { fret ->
            val text = row.lines[fret.line].texts.firstOrNull { it.column == fret.column } ?: return@forEach
            drawText(textLayoutResult = text.layout, color = color, topLeft = Offset(text.x, tops[fret.line] + text.y), alpha = alpha)
        }
    }
}

private const val HALF_COLUMN = 0.5f
private const val CORNER_PER_COLUMN = 0.6f
