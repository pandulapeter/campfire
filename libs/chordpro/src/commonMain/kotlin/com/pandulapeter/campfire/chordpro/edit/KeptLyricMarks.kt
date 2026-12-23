/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner.ScannedLine
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.MARK
import com.pandulapeter.campfire.chordpro.syntax.LyricMarkDirectives

/**
 * The strokes on lines of lyrics after their words were typed into as text, where nothing moved them with their letters
 * ([ChordProLyricMarks.withMarksKept]). The strokes standing together are followed as one: they say which line they were
 * drawn on, and the lines now below them what became of it.
 */
internal object KeptLyricMarks {

    /** [text] with every stroke on the letters it stood on in the first of [before] that holds it beside all of its neighbours. */
    fun kept(before: List<String>, text: String): String {
        val now = Reading(text)
        val readings = before.map { lazy { Before(Reading(it), now) } }
        val added = HashMap<Int, MutableList<String>>()
        val removed = HashSet<Int>()
        now.groups.filter { it.strokes.isNotEmpty() }.forEach { group ->
            val known = readings.firstNotNullOfOrNull { reading -> reading.value.takeIf { group in it.reading } } ?: return@forEach
            known.movedStrokes(group).forEach { (stroke, line, written) ->
                added.getOrPut(line) { mutableListOf() } += written
                removed += stroke.writtenRange
            }
        }
        if (removed.isEmpty()) return text
        val lines = ChordProLines.splitLines(text).flatMapIndexed { index, line -> added[index].orEmpty() + if (index in removed) emptyList() else listOf(line) }
        return ChordProLines.joinLines(lines, text)
    }

    /**
     * [text], what an edit made of [before], with every stroke going down over several lines ending on the line it did, but for
     * one the edit wrote itself. Told from the lines around the edit alone where it is within one, as nearly every letter typed is.
     */
    fun fallsFollowed(before: String, text: String): String {
        if (isWithinLine(before, text)) return text
        val now = Reading(text)
        val followed = Before(Reading(before), now).followedFalls()
        return if (followed.isEmpty()) text else ChordProLines.joinLines(ChordProLines.splitLines(text).mapIndexed { index, line -> followed[index] ?: line }, text)
    }

    /** Whether [text] is [before] with nothing but the words of one line of lyrics, and the strokes on it, written otherwise. */
    private fun isWithinLine(before: String, text: String): Boolean {
        val lines = ChordProLines.splitLines(before)
        val linesNow = ChordProLines.splitLines(text)
        val shorter = minOf(lines.size, linesNow.size)
        var start = 0
        while (start < shorter && lines[start] == linesNow[start]) start++
        var end = 0
        while (end < shorter - start && lines[lines.lastIndex - end] == linesNow[linesNow.lastIndex - end]) end++
        val changed = lines.subList(start, lines.size - end).filterNot(LyricMarkLines::isStroke)
        val changedNow = linesNow.subList(start, linesNow.size - end).filterNot(LyricMarkLines::isStroke)
        if (changed.isEmpty() && changedNow.isEmpty()) return true
        return listOf(changed, changedNow).all { it.size == 1 && it.single().trim().let { line -> line.isNotEmpty() && line[0] != '{' && line[0] != '#' } }
    }

    private val ScannedLine.writtenRange get() = index until index + writtenLines.size

    /** Strokes written one under the other, those of a run of tab, grid, or notation left out, right above the line [next] of [Reading.lines]. */
    private class Group(val strokes: List<ScannedLine>, val next: Int)

    /** One of the texts before, read as [reading], beside the text [now]. */
    private class Before(val reading: Reading, private val now: Reading) {

        /** Where each line of [reading] is in [now], and the lines of [now] that are one of them. */
        private val places by lazy { MovedLines.placesOf(reading.lines.map { it.raw }, now.lines.map { it.raw }, reading.lines.indices.toSet()) }
        private val taken by lazy { places.values.toHashSet() }

        /** The line of [reading] each of [now] was, by its place. */
        private val linesBefore by lazy { places.entries.associate { (line, place) -> place to line } }

        /** The line of [reading] each of [now] would be, counted from the nearest one above it that is still there. */
        private val expected by lazy {
            var last = -1
            IntArray(now.lines.size + 1) { line -> (linesBefore[line] ?: (last + 1)).also { last = it } }
        }

        /** Those of the strokes [group] that are to change, each with the written line it goes above and what it is written as. */
        fun movedStrokes(group: Group): List<Triple<ScannedLine, Int, List<String>>> {
            val drawn = reading.groupLike(group, expected[group.next]) ?: return emptyList()
            val line = reading.lyricBelow(drawn) ?: return emptyList()
            val home = places[line]
            val below = now.linesBelow(group, home, taken)
            // The words are gone and not the strokes, which the next line of lyrics has now.
            val first = below.firstOrNull() ?: return now.lyricsFrom(group.next).firstOrNull()?.let { refallen(group, line, it) }.orEmpty()
            // Lines typed or a blank one put between the strokes and their line part them from it; what was between them already may stay.
            val isParted = first - group.next != line - drawn.next
            if (below.last() == home) {
                val isMoved = below.size > 1 || isParted
                return group.strokes.mapNotNull { stroke ->
                    val written = refallen(stroke.raw, stroke.raw, line, home)
                    if (!isMoved && written == stroke.raw) return@mapNotNull null
                    Triple(stroke, if (isMoved) now.lines[home].index else stroke.index, if (written == stroke.raw) stroke.writtenLines else listOf(written))
                }
            }
            val change = WordChange.of(reading.wordsOf(line), below.map(now::wordsOf)) ?: return emptyList()
            return group.strokes.mapNotNull { stroke ->
                val (place, moved) = change.moved(stroke.raw)
                val written = refallen(stroke.raw, moved, line, below[place])
                when {
                    place > 0 || isParted -> Triple(stroke, now.lines[below[place]].index, if (written == stroke.raw) stroke.writtenLines else listOf(written))
                    written != stroke.raw -> Triple(stroke, stroke.index, listOf(written))
                    else -> null
                }
            }
        }

        /** The strokes of [now] going down over another number of lines than they did on the same line of [reading], by their written line. */
        fun followedFalls(): Map<Int, String> {
            val strokes = HashMap<Int, MutableSet<String>>()
            reading.groups.forEach { group -> reading.lyricsFrom(group.next).firstOrNull()?.let { line -> group.strokes.mapTo(strokes.getOrPut(line) { HashSet() }) { it.raw } } }
            return now.groups.flatMap { group ->
                val home = now.lyricsFrom(group.next).firstOrNull() ?: return@flatMap emptyList()
                val line = linesBefore[home] ?: return@flatMap emptyList()
                val kept = group.strokes.filter { it.writtenLines.size == 1 && it.raw in strokes[line].orEmpty() }
                refallen(Group(kept, group.next), line, home).map { (stroke, _, written) -> stroke.index to written.single() }
            }.toMap()
        }

        /**
         * Those of the strokes [group], on the line [line] of [reading] and now on [lineNow] of [now], that go down over another
         * number of lines, each where it is.
         */
        private fun refallen(group: Group, line: Int, lineNow: Int) = group.strokes.mapNotNull { stroke ->
            refallen(stroke.raw, stroke.raw, line, lineNow).takeIf { it != stroke.raw }?.let { Triple(stroke, stroke.index, listOf(it)) }
        }

        /**
         * The stroke now written as [written] going down as far as it did as [stroke] on the line [line] of [reading], now the line
         * [lineNow] of [now]: to the same last line, however many were added or taken out above that.
         */
        private fun refallen(stroke: String, written: String, line: Int, lineNow: Int): String {
            val fall = LyricMarkLines.markOf(stroke)?.fall ?: return written
            val covered = reading.lyricsFrom(line).take(MAX_COVERED).toList()
            val coveredNow = now.lyricsFrom(lineNow).take(MAX_COVERED).toList()
            val lines = LyricMarkLines.followedFall(fall.lines, last = covered.lastIndex, lastNow = coveredNow.lastIndex) { index ->
                places[covered[index]]?.let(coveredNow::binarySearch)?.takeIf { it >= 0 }
            }
            val mark = LyricMarkLines.markOf(written) ?: return written
            val refallen = with(LyricMarkLines) { mark.fallingTo(lines) }
            return if (refallen == mark) written else LyricMarkDirectives.withPlaces(written, refallen)
        }
    }

    /** No more lines than a stroke may go down over are looked through for the last of them. */
    private const val MAX_COVERED = LyricMark.MAX_FALL_LINES + 1

    /** The [lines] of a text that are no strokes, as the song reads them, and the strokes standing between them. */
    private class Reading(private val text: String) {

        val lines = mutableListOf<ScannedLine>()
        val groups = mutableListOf<Group>()
        private val byStroke = HashMap<String, MutableList<Group>>()
        private val drawnLines by lazy { ChordProLyricMarks.marksIn(text).keys }
        private val starts by lazy { groups.mapTo(HashSet()) { it.next } }

        init {
            var strokes = mutableListOf<ScannedLine>()
            fun close() {
                if (strokes.isEmpty()) return
                val group = Group(strokes.filter { stroke -> LyricMarkLines.markOf(stroke.raw).let { it == null || it.anchor == LyricMark.Anchor.CHARACTER } }, next = lines.size)
                groups += group
                group.strokes.distinctBy { it.raw }.forEach { byStroke.getOrPut(it.raw) { mutableListOf() } += group }
                strokes = mutableListOf()
            }
            ChordProLineScanner.read(text).forEach { line ->
                if (line.directive?.name == MARK) {
                    strokes += line
                } else {
                    close()
                    lines += line
                }
            }
            close()
        }

        operator fun contains(group: Group) = groupLike(group, 0) != null

        /** The strokes that are those of [group], others beside them or not: the ones nearest the line [near] of [lines]. */
        fun groupLike(group: Group, near: Int): Group? {
            val strokes = group.strokes.mapTo(HashSet()) { it.raw }
            val like = byStroke[strokes.first()] ?: return null
            var below = like.binarySearchBy(near) { it.next }.let { if (it < 0) -it - 1 else it }
            var above = below - 1
            while (above >= 0 || below < like.size) {
                val isBelow = above < 0 || below < like.size && like[below].next - near <= near - like[above].next
                val found = like[if (isBelow) below++ else above--]
                if (strokes.all { stroke -> found.strokes.any { it.raw == stroke } }) return found
            }
            return null
        }

        fun wordsOf(line: Int) = ChordProParser.parseLyrics(lines[line].raw).text

        /** The line of lyrics the strokes [group] are drawn on, null for ones drawn on none. */
        fun lyricBelow(group: Group) = lyricsFrom(group.next).firstOrNull()?.takeIf { lines[it].index in drawnLines }

        /**
         * The lines of lyrics the one drawn on may be now: those from the strokes [group] on until its own ([home]), or until
         * one that was there before ([taken]) or has strokes of its own.
         */
        fun linesBelow(group: Group, home: Int?, taken: Set<Int>): List<Int> {
            val below = mutableListOf<Int>()
            for (line in lyricsFrom(group.next)) {
                if (line in starts && line != group.next) break
                if (line == home) return below + line
                if (line in taken) break
                below += line
            }
            return below
        }

        /** The lines of lyrics from [line] on, past blank lines and directives, up to the end of their section or anything else drawn. */
        fun lyricsFrom(line: Int) = (line until lines.size).asSequence()
            .takeWhile { at ->
                val name = lines[at].directive?.name
                val isBoundary = name != null && (ChordProEnvironments.startOfEnvironment(name) != null || ChordProEnvironments.endOfEnvironment(name) != null)
                !isBoundary && !lines[at].isDelegated && WrittenDrawnRun.kindOf(lines[at].environment) == null
            }
            .filter { at -> lines[at].let { it.directive == null && !it.isSourceComment && it.trimmed.isNotEmpty() } }
    }
}
