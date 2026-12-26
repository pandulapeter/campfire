/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.document

import com.pandulapeter.campfire.chordpro.language.isStrongRtl
import com.pandulapeter.campfire.data.formats.document.PdfLineLayout.Positioned
import kotlin.math.abs

/** The superscripts and subscripts of a page, put on the lines they are set on. */
internal object PdfRaised {
    /**
     * The baselines and glyphs of [groups] (in baseline order) with each superscript or subscript run joined to the line
     * it is set on, where it belongs to the word it follows (`2nd`), never a line of its own: a run in smaller type
     * within about half an em of a neighbouring line's baseline, each glyph of it starting where that line's text or the run
     * itself ends and over none of that line's letters; in right-to-left text, ending where they start. An accidental raised so (TeX's `B♭`) may be in type of any size.
     * A chord stands over its syllable, so a chord row set tightly above its lyric stays a row of its own. Chords printed
     * beside the words are on no baseline of theirs, so a line of the words may stand between such a run and its own line, or
     * at the run's very height ([withoutRaised]).
     */
    fun attach(groups: List<List<Positioned>>): List<Pair<Double, List<Positioned>>> {
        val lines = groups.map { it.toMutableList() }
        val baselines = groups.map { it.first().y }
        // Linked rather than removed from a list, which would move every line after a run each time one joins its line.
        val previous = IntArray(lines.size) { it - 1 }
        val next = IntArray(lines.size) { if (it + 1 < lines.size) it + 1 else -1 }
        val isJoined = BooleanArray(lines.size)
        var work = 0L
        val charge = { comparisons: Long -> work += comparisons; work <= MAX_RAISED_WORK }
        var index = if (lines.isEmpty()) -1 else 0
        while (index >= 0) {
            val run = lines[index]
            val (after, before) = next[index] to previous[index]
            val isDrawn = run.any { it.span.text.isNotBlank() }
            val nearest = listOf(after, before, if (isDrawn && after >= 0) next[after] else -1, if (isDrawn && before >= 0) previous[before] else -1).filter { it >= 0 }
            val host = nearest.firstOrNull { belongsTo(run, baselines[it], lines[it], charge) }
            if (host != null) {
                lines[host] += withoutBlankLead(run)
                isJoined[index] = true
                if (previous[index] >= 0) next[previous[index]] = next[index]
                if (next[index] >= 0) previous[next[index]] = previous[index]
            }
            if (host == null && nearest.isNotEmpty()) withoutRaised(run) { part -> nearest.firstOrNull { belongsTo(part, baselines[it], lines[it], charge) }?.let { lines[it] += part } != null }
            index = next[index]
        }
        return lines.indices.filterNot { isJoined[it] }.map { baselines[it] to lines[it] }
    }

    /**
     * Takes out of [line] each part set an em or more behind the rest of it, in a type or at a height none of the rest is, that
     * [attach] finds a line for. A chord of a row stands clear of the lyric under it the same way, and is one of its own row.
     */
    private fun withoutRaised(line: MutableList<Positioned>, attach: (List<Positioned>) -> Boolean) {
        val parts = mutableListOf<MutableList<Positioned>>()
        var end = 0.0
        for (glyph in line.filter { it.span.text.isNotBlank() }.sortedBy { it.span.start }) {
            if (parts.isEmpty() || glyph.span.start - end >= glyph.span.size) parts += mutableListOf(glyph) else parts.last() += glyph
            end = maxOf(end, glyph.span.end)
        }
        if (parts.size < 2) return
        val sets = parts.map { part -> part.mapTo(mutableSetOf()) { it.span.size to it.y } }
        val uses = sets.flatten().groupingBy { it }.eachCount()
        line -= parts.filterIndexed { index, part -> index > 0 && sets[index].all { uses.getValue(it) == 1 } && attach(part) }.flatten().toSet()
    }

    /** Whether the [run] is raised on the line of [glyphs] at [y], read from the left, or from the right where it holds a letter that is. */
    private fun belongsTo(run: List<Positioned>, y: Double, glyphs: List<Positioned>, charge: (Long) -> Boolean) = isRaisedOn(run, y, glyphs, charge) ||
        charge(glyphs.size.toLong()) && glyphs.any { glyph -> glyph.span.text.any { isStrongRtl(it.code) } } && isRaisedOn(mirrored(run), y, mirrored(glyphs), charge)

    private fun mirrored(glyphs: List<Positioned>) = glyphs.map { it.copy(span = it.span.copy(start = -it.span.end, end = -it.span.start)) }

    private fun isRaisedOn(run: List<Positioned>, y: Double, glyphs: List<Positioned>, charge: (Long) -> Boolean): Boolean {
        if (!charge(glyphs.size.toLong())) return false
        // A line of blanks, which may be in larger type than the text under it, has nothing raised.
        val ink = glyphs.filter { it.span.text.isNotBlank() }.ifEmpty { return false }
        val size = ink.maxOf { it.span.size }
        val printed = run.filter { it.span.text.isNotBlank() }.ifEmpty { run }
        if (printed.any { it.span.size > size * RAISED_SIZE && it.span.text !in ACCIDENTALS } || printed.any { abs(it.y - y) > size * RAISED_OFFSET }) return false
        // Every glyph of the run is compared with every one of the line's, so a page setting thousands of runs beside one
        // line pays for the comparisons; once [MAX_RAISED_WORK] is spent, a run stays a line of its own.
        if (!charge(run.size.toLong() * (glyphs.size + run.size))) return false
        val ends = mutableListOf<Double>()
        // Raised against the very letter it follows, past the blanks between: a line may start with one as tall as two, or hold a banner's.
        val sorted = glyphs.sortedBy { it.span.start }
        val letters = sorted.zip(sorted.runningFold(size) { last, glyph -> if (glyph.span.text.isBlank()) last else glyph.span.size }.drop(1)) { glyph, letter -> glyph.span.end to letter }
        val tolerance = size * RAISED_ATTACHMENT
        val starts = startsWithBlanks(run)
        return printed.sortedBy { it.span.start }.all { glyph ->
            fun follows(end: Double, letter: Double) = (abs(glyph.span.start - end) <= tolerance || abs(starts.getValue(glyph) - end) <= tolerance) &&
                abs(glyph.y - y) <= letter * RAISED_OFFSET && (glyph.span.size in letter * SMALLEST_RAISED..letter * RAISED_SIZE || glyph.span.text in ACCIDENTALS)
            ink.none { it.span.start < glyph.span.end - tolerance && it.span.end > glyph.span.start + tolerance } &&
                (ends.any { abs(glyph.span.start - it) <= tolerance || abs(starts.getValue(glyph) - it) <= tolerance } || letters.any { (end, letter) -> follows(end, letter) }).also { if (it) ends += glyph.span.end }
        }
    }

    /** Where each glyph of [run] starts with the blanks printed right before it, which a suffix typed ` Maj7` has. */
    private fun startsWithBlanks(run: List<Positioned>): Map<Positioned, Double> {
        var start = 0.0
        var end = Double.NEGATIVE_INFINITY
        return run.sortedBy { it.span.start }.associateWith { glyph ->
            if (abs(glyph.span.start - end) > glyph.span.size * RAISED_ATTACHMENT) start = glyph.span.start
            start.also {
                if (glyph.span.text.isNotBlank()) start = glyph.span.end
                end = glyph.span.end
            }
        }
    }

    /** A raised [run] without the blanks before its first printed glyph, which starts where those right before it did: a suffix typed ` Maj7` is its chord's all the same. */
    private fun withoutBlankLead(run: List<Positioned>): List<Positioned> {
        val printed = run.sortedBy { it.span.start }.dropWhile { it.span.text.isBlank() }
        val first = printed.firstOrNull() ?: return run
        return listOf(first.copy(span = first.span.copy(start = startsWithBlanks(run).getValue(first)))) + printed.drop(1)
    }

    /** How many glyph comparisons the superscripts and subscripts of one set of lines may take. */
    private const val MAX_RAISED_WORK = 1L shl 24

    /** The largest share of its line's type a superscript or subscript is set in. */
    const val RAISED_SIZE = 0.8

    /** The smallest one: the text beside a letter as tall as two of its lines, or a staff's signs, is none of theirs. */
    private const val SMALLEST_RAISED = 0.35

    /** The signs raised beside a letter without being set in smaller type. */
    private val ACCIDENTALS = setOf("\u266d", "\u266e", "\u266f")

    /** How far, in ems of its line's type, a superscript's or subscript's baseline lies from its line's at most: half of one, as Word raises a chord's suffix, and what rounding its place adds. */
    const val RAISED_OFFSET = 0.55

    /** How far, in ems of its line's type, a superscript or subscript starts from the end of the text it follows at most. */
    const val RAISED_ATTACHMENT = 0.15
}
