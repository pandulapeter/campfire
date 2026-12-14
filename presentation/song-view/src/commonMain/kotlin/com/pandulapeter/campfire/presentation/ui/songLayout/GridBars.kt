/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songLayout

import com.pandulapeter.campfire.chordpro.grid.ChordProGridBars
import com.pandulapeter.campfire.chordpro.grid.GridBarLineKind
import com.pandulapeter.campfire.chordpro.model.GridStroke
import com.pandulapeter.campfire.chordpro.model.GridToken

/**
 * One `{start_of_grid}` line read as a chord chart: the label in its left [margin] (`Intro`), its [bars], and what is
 * written after the last of them ([trailing], a repeat count such as `x2`).
 */
internal data class GridBarLine(
    val margin: String?,
    val bars: List<GridBar>,
    val trailing: String?,
)

/**
 * One bar of a grid line, drawn as a box: the [opening] and [closing] edges its bar lines make of it, the [volta] its
 * opening bar line numbers it with (`1.`), and its [segments], which together last [beats]. Not [isBoxed] in a strum row
 * written without bar lines (`|s`), whose bars only keep the width of the ones over them.
 */
internal data class GridBar(
    val opening: GridEdge,
    val closing: GridEdge,
    val volta: String?,
    val segments: List<GridSegment>,
    val beats: Int,
    val isBoxed: Boolean = true,
)

/**
 * What the bar lines of a grid make of a box's side: [PLAIN] for `|`, [HEAVY] for `||` and the closing `|.`, and [REPEAT]
 * for a heavy one with the two dots of `|:` or `:|` inside it.
 */
internal enum class GridEdge { PLAIN, HEAVY, REPEAT }

/** A part of a [GridBar] as wide as its [beats]. */
internal sealed interface GridSegment {
    val beats: Int

    /**
     * One chord or several (`C~G`), or a strum row's arrows, [strokes] saying what each is, played on the cell the segment
     * starts on and held for its beats.
     */
    data class Chord(val names: List<String>, override val beats: Int, val strokes: List<GridStroke?>? = null) : GridSegment

    /** Beats in which the chord before is still held: an empty bar, or the beats before a bar's first chord. */
    data class Hold(override val beats: Int) : GridSegment

    /** `%` or `%%`: the last one or two [bars] played again, which a file writes on purpose, so the sign is kept. */
    data class Repeat(val bars: Int, override val beats: Int) : GridSegment
}

/**
 * The lines of one run of a grid as chord chart lines, from the bars [ChordProGridBars] reads, which playing reads as
 * well. A cell is a beat: a chord starts a segment, a `.` or a `/` lengthens the one before it, or holds the previous
 * bar's chord where the bar starts with one. A bar that is empty, or holds nothing but a repeat sign, lasts the run's
 * most common bar length ([ChordProGridBars.commonBarLength]), and the bar after a `%%` that is empty has no segment,
 * since the sign standing over both bars says what it holds.
 */
internal fun gridBarLinesOf(run: List<List<GridToken>>): List<GridBarLine> {
    val lines = ChordProGridBars.linesOf(run)
    val commonLength = ChordProGridBars.commonBarLength(lines)
    return lines.map { line ->
        GridBarLine(
            margin = line.margin,
            bars = line.bars.map { bar ->
                val segments = when {
                    bar.isCoveredByRepeat -> emptyList()
                    bar.cells.isEmpty() -> listOf(GridSegment.Hold(commonLength))
                    bar.isTimed -> bar.cells.segments()
                    else -> listOf(GridSegment.Repeat(bars = bar.repeatedBars, beats = commonLength))
                }
                GridBar(
                    opening = if (bar.opening.opensRepeat) GridEdge.REPEAT else GridEdge.PLAIN,
                    closing = bar.closing.edge,
                    volta = bar.voltaLabel?.let { "$it." },
                    segments = segments,
                    beats = if (bar.isTimed) bar.cells.size else commonLength,
                    isBoxed = line.hasBarLines,
                )
            },
            trailing = line.trailing,
        )
    }
}

private val GridBarLineKind.edge
    get() = when {
        closesRepeat -> GridEdge.REPEAT
        this == GridBarLineKind.DOUBLE || this == GridBarLineKind.FINAL -> GridEdge.HEAVY
        else -> GridEdge.PLAIN
    }

private fun List<GridToken>.segments(): List<GridSegment> = buildList {
    this@segments.forEach { cell ->
        when (cell) {
            is GridToken.Chord -> add(GridSegment.Chord(names = cell.name.split(CHORD_SEPARATOR), beats = 1))
            is GridToken.Strum -> add(GridSegment.Chord(names = cell.strokes.map { it.arrow }, beats = 1, strokes = cell.strokes))
            is GridToken.Repeat -> add(GridSegment.Repeat(bars = cell.text.length, beats = 1))
            else -> when (val last = lastOrNull()) {
                null -> add(GridSegment.Hold(1))
                is GridSegment.Chord -> set(lastIndex, last.copy(beats = last.beats + 1))
                is GridSegment.Hold -> set(lastIndex, last.copy(beats = last.beats + 1))
                is GridSegment.Repeat -> set(lastIndex, last.copy(beats = last.beats + 1))
            }
        }
    }
}

/**
 * The characters a stroke is drawn as, all of which the app's fonts have (Inter lacks the dedicated arrows): its
 * direction's arrow, then a mark as notation writes one beside a note, a wavy line for an arpeggio, a cross for a muted
 * stroke, a dot for staccato, and `>` for an accent; a bare `x`, which strums nothing, is its cross alone.
 */
private val GridStroke?.arrow: String
    get() {
        if (this == null) return ""
        val arrow = when (direction) {
            GridStroke.Direction.DOWN -> "↓"
            GridStroke.Direction.UP -> "↑"
            null -> ""
        }
        val mark = when (kind) {
            GridStroke.Kind.PLAIN -> ""
            GridStroke.Kind.ARPEGGIO -> "~"
            GridStroke.Kind.MUTED -> "×"
            GridStroke.Kind.STACCATO -> "·"
        }
        return arrow + mark + if (isAccent) ">" else ""
    }

private const val CHORD_SEPARATOR = "~"
