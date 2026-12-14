/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.syntax

import com.pandulapeter.campfire.chordpro.model.GridStroke
import com.pandulapeter.campfire.chordpro.model.GridToken

/**
 * The strum rows of a grid: those whose first bar line carries an `S` (`|S dn~up |`), or an `s` for one written without
 * bar lines. Their cells hold strokes (`u`, `dn+`, `x`), which `d` is read as whatever the notation, and may hold chords.
 */
internal object GridStrums {

    private val strokeRegex = Regex("(up?|dn?)x?[as]?\\+?|x")

    /** Whether [firstWord], the first of a grid row, makes it a strum row. */
    fun opensRow(firstWord: String) = firstWord.last().lowercaseChar() == 's' && ChordProTokens.isBar(firstWord.dropLast(1))

    /** The tokens of a strum row's [words], one for each. */
    fun parseRow(words: List<String>): List<GridToken> {
        val lastBarIndex = words.indexOfLast(ChordProTokens::isBar).coerceAtLeast(0)
        val isMarginText = lastBarIndex > 0 && words.drop(lastBarIndex + 1).any { strumOf(it) == null && it != BEAT }
        return words.mapIndexed { index, word ->
            when {
                index == 0 || ChordProTokens.isBar(word) -> GridToken.Bar(word)
                index > lastBarIndex && isMarginText -> GridToken.Text(word)
                word == BEAT -> GridToken.Beat
                word == "%" || word == "%%" -> GridToken.Repeat(word)
                word == "/" -> GridToken.Text(word)
                else -> strumOf(word) ?: GridToken.Chord(word)
            }
        }
    }

    private fun strumOf(cell: String): GridToken.Strum? {
        val strokes = cell.split(ChordProTokens.GRID_CELL_CHORD_SEPARATOR).map { if (it == BEAT) "" else it }
        if (strokes.all { it.isEmpty() } || strokes.any { it.isNotEmpty() && !strokeRegex.matches(it) }) return null
        return GridToken.Strum(text = cell, strokes = strokes.map(::strokeOf))
    }

    /** [stroke], which [strokeRegex] matches, read; null for an empty part. A muted stroke also written `a` or `s` is muted. */
    private fun strokeOf(stroke: String): GridStroke? {
        if (stroke.isEmpty()) return null
        if (stroke == "x") return GridStroke.MUTED
        val modifiers = stroke.drop(if (stroke.getOrNull(1) == 'p' || stroke.getOrNull(1) == 'n') 2 else 1)
        return GridStroke(
            direction = if (stroke.first() == 'u') GridStroke.Direction.UP else GridStroke.Direction.DOWN,
            kind = when {
                'x' in modifiers -> GridStroke.Kind.MUTED
                'a' in modifiers -> GridStroke.Kind.ARPEGGIO
                's' in modifiers -> GridStroke.Kind.STACCATO
                else -> GridStroke.Kind.PLAIN
            },
            isAccent = modifiers.endsWith('+'),
        )
    }

    private const val BEAT = "."
}
