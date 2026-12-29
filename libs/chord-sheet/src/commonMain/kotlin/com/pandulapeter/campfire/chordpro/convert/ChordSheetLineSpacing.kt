/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isRowOfSeveral

/**
 * The blank lines a page's layout puts between a song's lines, told from the ones that part its stanzas: a page that sets
 * every line, or every lyric with the chord row over it, as a paragraph of its own copies with a blank line after each,
 * which would keep chord rows from their lyrics and end a section at its first line.
 */
internal object ChordSheetLineSpacing {

    private enum class Kind { ROW, LYRIC, HEADING, STAFF }

    /** The printed lines [from] until [until] with no blank line among them. */
    private class Paragraph(val from: Int, val until: Int, kinds: List<Kind>) {
        val first = kinds[from]
        val last = kinds[until - 1]
        private val lyrics = (from until until).count { kinds[it] == Kind.LYRIC }
        val isSung = lyrics > 0 && (from until until).none { kinds[it] == Kind.STAFF }
        val isOneLyric = isSung && lyrics == 1

        /** One lyric, with or without a chord row over it, and nothing else. */
        val isUnit = isOneLyric && last == Kind.LYRIC && (until - from == 1 || until - from == 2 && first == Kind.ROW)
    }

    /**
     * [lines] without the blank lines that only space them out, [candidates] being the rows that may be chords. A sheet
     * with neither a row of several chords nor chords in brackets among its words keeps every one, and so does the header
     * above the first row, heading, or line with such chords, unless it has rows and no two lines of the sheet touch. What
     * stays between two lines of a sheet spaced out so is one blank line, a stanza's break.
     */
    fun singleSpaced(lines: List<Rendered>, candidates: List<List<Token>?>): List<Rendered> {
        val printed = lines.indices.filter { lines[it].text.isNotBlank() }
        val hasRows = candidates.any(::isRowOfSeveral)
        if (printed.size < FEWEST_LINES || !hasRows && lines.none(ChordSheetConverter::showsInlineChords)) return lines
        val kinds = printed.mapIndexed { at, index ->
            val text = lines[index].text.trim()
            when {
                candidates[index] != null -> Kind.ROW
                STAFF_DASHES in text -> Kind.STAFF
                isHeading(lines[index], isUnderRow = at > 0 && printed[at - 1].let { LineKinds.isSungUnder(lines[it], candidates[it], text, isRowNext = printed.getOrNull(at + 1)?.let(candidates::get) != null) }) || text.startsWith('[') && text.endsWith(']') && !ChordSheetConverter.showsInlineChords(lines[index]) -> Kind.HEADING
                else -> Kind.LYRIC
            }
        }
        val gaps = IntArray(printed.size - 1) { printed[it + 1] - printed[it] - 1 }
        val before = gaps.sum()
        // Chords in brackets are on their lyrics already, so there lines alike apart say nothing.
        val isApart = hasRows && isEveryLineApart(kinds, gaps)
        val start = if (isApart) 0 else printed.indices.first { kinds[it] == Kind.ROW || kinds[it] == Kind.HEADING || ChordSheetConverter.showsInlineChords(lines[printed[it]]) }
        joinRows(kinds, gaps, start)
        joinLines(kinds, gaps, start, isApart, hasInlineChords = lines.any(ChordSheetConverter::showsInlineChords))
        joinPairs(kinds, gaps, start, hasRows)
        if (gaps.sum() == before) return lines
        for (at in start until gaps.size) gaps[at] = minOf(gaps[at], 1)
        return lines.subList(0, printed.first()) + printed.flatMapIndexed { at, index ->
            lines.subList(index, index + 1 + (gaps.getOrNull(at) ?: (lines.lastIndex - index)))
        }
    }

    /**
     * Whether no two lines touch. A staff's strings, closed up before the sheet is read here, count for nothing beside two
     * chord rows or more set over lyrics; a sheet of tabs keeps its blank lines, one row over a remark among them too.
     */
    private fun isEveryLineApart(kinds: List<Kind>, gaps: IntArray): Boolean {
        val touching = gaps.indices.filter { gaps[it] == 0 }
        return touching.isEmpty() || touching.all { kinds[it] == Kind.STAFF && kinds[it + 1] == Kind.STAFF } &&
            gaps.indices.count { kinds[it] == Kind.ROW && kinds[it + 1] == Kind.LYRIC } >= 2
    }

    /** A word as likely sung is a heading here unless it stands [isUnderRow], as [LineKinds] reads it. */
    private fun isHeading(line: Rendered, isUnderRow: Boolean) = line.heading?.let { !it.isAmbiguous || !isUnderRow } == true

    /**
     * Closes the [gaps] between the chord rows and their lyrics where a sheet sets a blank line there and none after the
     * lyric: a stanza never breaks between a row and its lyric while the next row touches it. A sheet ending in a row, or whose
     * first row touches the lyric over it, has its chords under the lyrics as likely, and breaks its stanzas there.
     */
    private fun joinRows(kinds: List<Kind>, gaps: IntArray, start: Int) {
        val parted = (start until gaps.lastIndex).filter { kinds[it] == Kind.ROW && kinds[it + 1] == Kind.LYRIC && gaps[it] == 1 && gaps[it + 1] == 0 && kinds[it + 2] == Kind.ROW }
        val touching = (start until gaps.size).count { kinds[it] == Kind.ROW && kinds[it + 1] == Kind.LYRIC && gaps[it] == 0 }
        if (parted.size < 2 || parted.size <= touching || kinds.last() == Kind.ROW) return
        val firstRow = kinds.indexOf(Kind.ROW)
        if (firstRow > 0 && gaps[firstRow - 1] == 0 && kinds[firstRow - 1] == Kind.LYRIC) return
        for (at in start until gaps.size) if (gaps[at] == 1 && kinds[at] == Kind.ROW && kinds[at + 1] == Kind.LYRIC) gaps[at] = 0
    }

    /**
     * Closes the [gaps] of a sheet whose every line stands alone: no two of its lines but a staff's strings touch
     * ([isApart]), or its chord rows stand apart from the one lyric under each. A gap beside a line that touches another is
     * a stanza's, and a staff's strings are closed up among themselves alone. Where lyrics have their chords in
     * brackets ([hasInlineChords]), a row or two over them are an intro's, whose distance from them is no line's.
     */
    private fun joinLines(kinds: List<Kind>, gaps: IntArray, start: Int, isApart: Boolean, hasInlineChords: Boolean) {
        val rowsOverLyrics = (start until gaps.size).filter { kinds[it] == Kind.ROW && kinds[it + 1] == Kind.LYRIC }
        val apart = rowsOverLyrics.filter { gaps[it] > 0 && gaps.getOrNull(it + 1) != 0 }.map { gaps[it] }
        val isTouching = rowsOverLyrics.count { gaps[it] == 0 } * TOUCHING_SHARE > apart.size
        if (!isApart && (apart.size < FEWEST_ROWS || isTouching)) return
        val usual = usualOf(apart).takeUnless { hasInlineChords && apart.size < FEWEST_ROWS } ?: gaps.min()
        val isAlone = kinds.indices.map { gaps.getOrNull(it - 1) != 0 && gaps.getOrNull(it) != 0 }
        for (at in start until gaps.size) {
            if (gaps[at] <= usual && isAlone[at] && isAlone[at + 1] && (kinds[at] == Kind.STAFF) == (kinds[at + 1] == Kind.STAFF)) gaps[at] = 0
        }
    }

    /**
     * Closes the [gaps] of a sheet whose every lyric stands alone with its chord row: four fifths of its sung paragraphs
     * hold one lyric. Only where larger gaps or headings part the song's stanzas, since otherwise nothing on the page says
     * where one ends, and never between two paragraphs of several lyrics each. A page with its chords in brackets
     * (not [hasRows]) may as well have stanzas of one line under its headings, so there only larger gaps tell.
     */
    private fun joinPairs(kinds: List<Kind>, gaps: IntArray, start: Int, hasRows: Boolean) {
        val paragraphs = mutableListOf<Paragraph>()
        var from = start
        for (at in start..gaps.size) {
            if (at < gaps.size && gaps[at] == 0) continue
            paragraphs += Paragraph(from, at + 1, kinds)
            from = at + 1
        }
        val sung = paragraphs.filter { it.isSung }
        if (sung.count { it.isOneLyric } * 5 < sung.size * 4) return
        val usual = usualOf(paragraphs.zipWithNext().filter { (a, b) -> a.isUnit && b.isUnit }.map { (a, _) -> gaps[a.until - 1] }) ?: return
        val neighbours = paragraphs.zipWithNext().filter { (a, b) -> a.isSung && b.isSung && a.last == Kind.LYRIC && b.first != Kind.HEADING }
        val spacing = neighbours.filter { (a, b) -> gaps[a.until - 1] <= usual && (a.isOneLyric || b.isOneLyric) }
        val isParted = if (hasRows) {
            neighbours.count { (a, _) -> gaps[a.until - 1] > usual } >= FEWEST_BREAKS || (start until kinds.size).any { kinds[it] == Kind.HEADING }
        } else {
            (start until gaps.size).count { gaps[it] > usual } >= FEWEST_BREAKS
        }
        if (spacing.size < FEWEST_GAPS || !isParted) return
        spacing.forEach { (a, _) -> gaps[a.until - 1] = 0 }
    }

    /** The most common of [gaps], the smaller of two as common; null for none. */
    private fun usualOf(gaps: List<Int>) = gaps.groupingBy { it }.eachCount().entries.minWithOrNull(compareBy({ -it.value }, { it.key }))?.key

    private const val STAFF_DASHES = "--"
    private const val FEWEST_LINES = 4
    private const val FEWEST_ROWS = 3
    private const val FEWEST_GAPS = 4
    private const val FEWEST_BREAKS = 2

    /** A sheet with more than one row in this many set right over its lyric does not set its rows apart. */
    private const val TOUCHING_SHARE = 5
}
