/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.abc

import com.pandulapeter.campfire.chordpro.abc.AbcBars.Placed
import com.pandulapeter.campfire.chordpro.abc.AbcBars.Token

/** The chord symbols of an ABC tune as the lines of a chord grid, for a page that shows the chords without the staff. */
public object AbcChordGrid {

    /**
     * The lines of the grid of [tune], as `{start_of_grid}` holds them and an import writes them, one per line of music, its
     * chords as the tune spells them; none for a tune with no chord symbol.
     *
     * @param shownNotes The notes of the tune a page draws, by where each is written in [tune] (or what stands before it, an
     *   accidental), and whether it is on the part of the page asked for: the grid is then of the bars with those alone, the
     *   first of them naming the chord it goes on with. Every bar where it is empty, or names no note of the voice the chords
     *   are written over.
     */
    public fun linesOf(tune: String, shownNotes: Map<Int, Boolean> = emptyMap()): List<String> {
        val lines = tune.split('\n')
        val headerEnd = AbcToChordPro.headerEnd(lines)
        val placed = AbcBars.placedLines(lines.drop(headerEnd), start = lines.take(headerEnd).sumOf { it.length + 1 })
        return AbcGrid.sections(shownOf(placed, visibilityOf(tune, shownNotes))).flatMap { it.lines }
    }

    /** [shownNotes] by where the note itself is written, one drawn at its own place counting over one drawn before it. */
    private fun visibilityOf(tune: String, shownNotes: Map<Int, Boolean>): Map<Int, Boolean> {
        if (shownNotes.isEmpty()) return emptyMap()
        val starts = AbcBars.noteStarts(tune)
        val visibility = mutableMapOf<Int, Boolean>()
        shownNotes.entries.sortedBy { it.key }.forEach { (offset, isShown) ->
            val index = starts.binarySearch(offset).let { if (it >= 0) it else -it - 1 }
            starts.getOrNull(index)?.let { visibility[it] = isShown }
        }
        return visibility
    }

    /** The tokens between two bar lines, or those of the bar lines between two bars, each with the line of music it is on. */
    private class Group(val isBarLine: Boolean) {
        val tokens = mutableListOf<Pair<Int, Placed>>()
    }

    private fun shownOf(lines: List<List<Placed>>, visibility: Map<Int, Boolean>): List<List<Token>> {
        val groups = mutableListOf<Group>()
        lines.forEachIndexed { line, tokens ->
            tokens.forEach { placed ->
                val isBarLine = placed.token is Token.Bar || placed.token is Token.Volta
                if (groups.lastOrNull()?.isBarLine != isBarLine) groups += Group(isBarLine)
                groups.last().tokens += line to placed
            }
        }
        // A bar with no note drawn (rests alone) goes with the one before it, and one opening the tune with the one after.
        val written = groups.map { group -> if (group.isBarLine) null else group.tokens.firstNotNullOfOrNull { (_, placed) -> visibility[placed.at].takeIf { placed.token is Token.Note } } }
        val first = written.firstNotNullOfOrNull { it } ?: return lines.map { line -> line.map { it.token } }
        var last = first
        val isShown = written.map { shown -> (shown ?: last).also { last = it } }
        val shownLines = lines.map { mutableListOf<Token>() }
        var chord: Token.Chord? = null
        var isAfterCut = false
        groups.forEachIndexed { index, group ->
            if (group.isBarLine) {
                val isBeforeShown = index < groups.lastIndex && isShown[index + 1]
                val isAfterShown = index > 0 && isShown[index - 1]
                // The number of an ending is the bar's after it.
                group.tokens.filter { (_, placed) -> isBeforeShown || isAfterShown && placed.token is Token.Bar }.forEach { (line, placed) -> shownLines[line] += placed.token }
            } else {
                val chords = group.tokens.mapNotNull { (_, placed) -> placed.token as? Token.Chord }
                if (isShown[index]) {
                    if (isAfterCut && chords.isEmpty()) chord?.let { shownLines[group.tokens.first().first] += it }
                    group.tokens.forEach { (line, placed) -> shownLines[line] += placed.token }
                }
                isAfterCut = !isShown[index]
                chord = chords.lastOrNull() ?: chord
            }
        }
        return shownLines
    }
}
