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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.chord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.chordName
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.chordRow
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isCharacterColumns
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isPositioned
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.noChord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.note
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.noteText
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.parentheses
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChordName
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.tokens
import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter.isChordLine
import com.pandulapeter.campfire.chordpro.convert.ChordSheetText.clean
import com.pandulapeter.campfire.chordpro.edit.ChordProLiteralText
import com.pandulapeter.campfire.chordpro.language.isEuropeanAlphabet
import com.pandulapeter.campfire.chordpro.language.isStrongRtl
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProRowMarks
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.ANNOTATION_MARKER
import com.pandulapeter.campfire.chordpro.text.Graphemes
import com.pandulapeter.campfire.chordpro.text.findAllInOnePass
import com.pandulapeter.campfire.chordpro.text.replaceInOnePass
import kotlin.math.abs
import kotlin.math.roundToInt

/** How a chord row's chords are set into the lyric under it, or written on a line of their own. */
internal object ChordSheetChordPlacement {
    /**
     * A chord row with no lyric under it. Its playing note is written as an annotation, so that it stands on the row with
     * the chords rather than as a lyric under them; one after a lyric line stays text, since the line has words already.
     */
    internal fun bracketed(row: List<Token>, chordRow: ChordRow?) = chordRow?.notes.orEmpty().toSet().let { notes ->
        (row + notes).sortedBy { it.index }.joinToString(" ") {
            when {
                it in notes -> note(it.text)
                rowChord(it.text) -> "[${rowChordName(it.text)}]"
                else -> it.text
            }
        }
    } +
        chordRow?.annotation?.let { note ->
            val inner = noteText(note)
            " " + if (inner.isEmpty()) ChordProLiteralText.escape(note) else "[$ANNOTATION_MARKER$inner]"
        }.orEmpty()

    /**
     * A row of three or more chords typed one space apart over a lyric more than twice its length lost its columns
     * when it was copied, so placing its chords by them would set them all into the lyric's first word. It is written
     * above the lyric instead, set in past it or not, unless it stands at the lyric's end
     * ([ChordSheetRowColumns.reachesLastWord]); two chords over a short line may well be meant where they stand, unless the
     * whole song lost its columns.
     */
    internal fun isUnaligned(row: Rendered, tokens: List<Token>, lyric: Rendered) = isCharacterColumns(row) && !isPositioned(tokens) &&
        tokens.count { rowChord(it.text) } >= 3 && Graphemes.width(lyric.text.trim()) > row.text.trim().length * 2 &&
        !ChordSheetRowColumns.reachesLastWord(row, tokens, lyric)

    /**
     * [text] with what would read as ChordPro made plain ([ChordProLiteralText]), but where it [hasInlineChords] the
     * brackets that hold one, or a sign a site writes for one (`[']`, `[7]`, `[(G]`).
     */
    private fun escaped(text: String, hasInlineChords: Boolean): String {
        val plain = ChordProLiteralText.escape(text)
        if (!hasInlineChords) return plain
        val restored = StringBuilder(plain)
        for (bracket in ChordProDirectives.brackets(text)) {
            val name = bracket.content.trim('(', ')', ',', ' ', '\'', '*')
            // A sheet's own signs (`[F♯]`) are written the way the song's other chords are.
            if (chord(bracket.content)) chordName(bracket.content).takeIf { it.length == bracket.content.length }?.forEachIndexed { index, char -> restored[bracket.range.first + 1 + index] = char }
            if (bracket.content.startsWith(ANNOTATION_MARKER) || name.none(Char::isLetter) || name.length == 1 || name in noChord || chord(name)) {
                restored[bracket.range.first] = '['
                restored[bracket.range.last] = ']'
            }
        }
        return restored.toString()
    }

    internal fun inline(line: Rendered, convertParentheses: Boolean): String {
        // Escape prose first, then insert only the chord tokens the classifier accepted.
        val replacements = mutableListOf<Triple<Int, Int, String>>()
        if (convertParentheses) parentheses.findAllInOnePass(line.text).filter { chord(it.groupValues[1]) }.forEach {
            replacements += Triple(it.range.first, it.range.last + 1, chordName(it.groupValues[1]))
        }
        val styledRuns = mutableListOf<ChordSheet.Span>()
        var run: ChordSheet.Span? = null
        val runText = StringBuilder()
        fun flushRun() {
            run?.let { styledRuns += it.copy(text = runText.toString()) }
            run = null
            runText.clear()
        }
        for (span in line.source.spans) {
            if (!span.isBold && !span.isRaised) { flushRun(); continue }
            val previous = run
            if (previous == null || previous.isBold != span.isBold || previous.isRaised != span.isRaised ||
                abs(previous.end - span.start) >= span.size * 0.1) {
                flushRun()
                run = span
            } else run = previous.copy(end = span.end)
            runText.append(span.text)
        }
        flushRun()
        val chordLine = isChordLine(line.text)
        // Stacked chords are padded back over the glyphs before them, so positions are only searched by halving where
        // they never go back; anywhere else the linear scan is the one that finds the right glyph.
        val isMonotone = line.positions.indices.drop(1).all { line.positions[it - 1] <= line.positions[it] }
        for (span in styledRuns) if (!chordLine && chord(span.text.trim())) {
            val start = if (isMonotone) {
                firstIndex(line.positions.size) { line.positions[it] > span.start - 0.01 }
                    .takeIf { it < line.positions.size && line.positions[it] < span.start + 0.01 } ?: -1
            } else line.positions.indexOfFirst { abs(it - span.start) < 0.01 }
            if (start >= 0) replacements += Triple(start, start + clean(span.text).length, chordName(span.text.trim()))
        }
        val text = escaped(line.text, line.hasInlineChords)
        return buildString {
            var cursor = 0
            for ((start, end, value) in replacements.sortedBy { it.first }) {
                // A replacement overlapping the one before it would rewrite text that is already a chord, so it is dropped.
                if (start < cursor || end > text.length || text.getOrNull(start - 1) == '[' || !Graphemes.isBoundary(text, start) || !Graphemes.isBoundary(text, end)) continue
                append(text, cursor, start)
                append("[$value]")
                cursor = end
            }
            append(text, cursor, text.length)
        }
    }

    /**
     * The lyric without the dashes the ChordPro app fills a chord's width with where the chord has no syllable of its
     * own (`tonight[Db][Eb7]` prints as "tonight---" under them): a run of two or more ending the line, under a chord.
     */
    private fun withoutChordFill(chords: Rendered, lyrics: Rendered): Rendered {
        val text = lyrics.text.trimEnd()
        val start = text.indexOfLast { it != '-' } + 1
        if (text.length - start < 2 || start > 0 && text[start - 1] == ' ') return lyrics
        val x = lyrics.positions.getOrNull(start) ?: return lyrics
        val chordPositions = chordRow(chords)?.tokens.orEmpty().filter { rowChord(it.text) }.mapNotNull { chords.positions.getOrNull(it.index) }
        if (chordPositions.none { it >= x - 0.01 }) return lyrics
        return lyrics.copy(
            text = text.substring(0, start),
            positions = lyrics.positions.copyOf(start),
            source = lyrics.source.copy(spans = lyrics.source.spans.filter { it.start < x - 0.01 }),
        )
    }

    internal fun merge(chords: Rendered, lyricLine: Rendered, convertParentheses: Boolean): String {
        val lyrics = withoutChordGaps(chords, withoutChordPadding(chords, withoutChordFill(chords, lyricLine)))
        val insertions = mutableMapOf<Int, MutableList<String>>()
        // The left edge of the leftmost chord set at each index, which tells a right-to-left row's padding from its spaces.
        val chordLefts = mutableMapOf<Int, Double>()
        val starts = tokens(lyrics.text).map { it.index }
        val positions = lyrics.positions
        // The binary searches below need positions and spans that never go back, which padding stacked chords breaks;
        // such a line keeps the linear searches, which are right for any order.
        val isMonotone = positions.indices.drop(1).all { positions[it - 1] <= positions[it] }
        val spans = lyrics.source.spans
        val spansSorted = spans.indices.drop(1).all { spans[it - 1].start <= spans[it].start }
        // The width of a column of each span, counted once: a line measured as one span may hold a chord over every word.
        val columnWidths = DoubleArray(spans.size) { Double.NaN }
        val columnWidthOf = { index: Int ->
            columnWidths[index].takeUnless { it.isNaN() } ?: spans[index].let { (it.end - it.start) / Graphemes.width(it.text).coerceAtLeast(1) }
                .also { columnWidths[index] = it }
        }
        val suffixMin = positions.copyOf()
        for (index in suffixMin.lastIndex - 1 downTo 0) suffixMin[index] = minOf(suffixMin[index], suffixMin[index + 1])
        val prefixMaxEnd = DoubleArray(spans.size)
        for (index in spans.indices) prefixMaxEnd[index] = maxOf(spans[index].end, prefixMaxEnd.getOrNull(index - 1) ?: Double.NEGATIVE_INFINITY)
        var previous = 0
        val row = chordRow(chords)
        // Behind the words a repeat count stands past them all, where it is the whole line that is sung again.
        val counts = if (chords.isBehindWords) row?.tokens.orEmpty().filter { ChordProRowMarks.repeatCount.matches(it.text) } else emptyList()
        // One closing any other row does too, and says so after the line it is printed over, whatever syllable it stands at;
        // one of three figures or more is a chord's fingering (`x342`).
        val closing = if (chords.isBehindWords) emptyList() else row?.tokens.orEmpty().takeLastWhile { ChordProRowMarks.repeatCount.matches(it.text) && it.text.count(Char::isDigit) <= MOST_COUNT_DIGITS }
        val notes = (row?.notes.orEmpty() + counts).toSet()
        val lyricsEnd = lyrics.source.spans.lastOrNull { it.text.isNotBlank() }?.end
        // A chord is hung from its syllable by eye, or by the columns of a plain text, so the edge it hangs from is looked
        // for within an em of the lyric's type.
        val bidiTolerance = lyrics.source.spans.firstOrNull { it.pieces.isNotEmpty() }?.size ?: 1.0
        val bidiLookup = lyrics.bidi?.lookup(lyrics.text.length, bidiTolerance, isCharacterColumns(lyrics))
        val chordEnds by lazy(LazyThreadSafetyMode.NONE) { ChordRowEnds(chords) }
        // Where the lyric's last cluster ends: as many columns of its span past where it starts as it takes, a wide one two.
        val rightEdge by lazy(LazyThreadSafetyMode.NONE) {
            val span = lyrics.source.spans.lastOrNull()
            val columnWidth = span?.let { (it.end - it.start) / Graphemes.width(it.text).coerceAtLeast(1) } ?: 1.0
            val last = Graphemes.clusterStart(lyrics.text, lyrics.text.length - 1)
            lyrics.positions[last] + columnWidth * Graphemes.clusterWidth(lyrics.text, last, lyrics.text.length).coerceAtLeast(1)
        }
        // A layout that measures a chord's offset apart from drawing the lyric's glyphs rounds the two differently, so a
        // chord meant for a glyph may start a hair before it, which is still the glyph and never the end of the one before.
        // Only a glyph drawn where its own span starts is placed that exactly; one spaced evenly through a longer span is
        // an estimate the rounding would only push further off.
        val em = lyrics.source.spans.firstOrNull { it.text.isNotBlank() }?.size ?: 1.0
        val rounding = em * GLYPH_ROUNDING
        val drawnStarts = lyrics.source.spans.map { it.start }.sorted()
        var isAttachedAtEnd = false
        // Bar lines and the counts between the chords mean nothing over a lyric, but "no chord" says where the playing stops.
        for (word in (row?.tokens.orEmpty().filter { rowChord(it.text) || it.text in noChord } + notes).sortedBy { it.index }) {
            // A right-to-left annotation is written in its reading order over its glyphs, its first character at its
            // right end: over a lyric read by its positions rather than by the edges of its glyphs, it stands where its
            // leftmost glyph does, as a left-to-right chord stands where its first one does.
            val x = if (lyrics.bidi != null) chords.positions.getOrNull(word.index) ?: 0.0 else {
                word.text.indices.mapNotNull { chords.positions.getOrNull(word.index + it) }.minOrNull() ?: 0.0
            }
            val after = firstIndex(suffixMin.size) { suffixMin[it] > x }
            var at = (after - 1).coerceAtLeast(0)
            // A wide glyph of a script written in syllables (an Indic syllable, a conjunct, a CJK character) is hung from by
            // eye, and a chord over its last stretch is the next one's. A Latin, Greek, or Cyrillic letter never is, though
            // proportional type draws many of them over half an em wide: a chord that far into one is still over it.
            val glyph = if (after in 1..positions.lastIndex) positions[after] - positions[after - 1] else 0.0
            val isWide = glyph >= em * WIDE_GLYPH && isOfWideSyllables(lyrics.text, after - 1)
            var isOnNextGlyph = false
            positions.getOrNull(after)?.takeIf { it - x <= (if (isWide) glyph * GLYPH_END else rounding) && isDrawnStart(drawnStarts, it) }?.let {
                at = after
                isOnNextGlyph = isWide && it - x > rounding
            }
            // A row holding right-to-left text runs both ways, so its chords are set where they stand rather than in the
            // order they are read off the chord row, which is left to right.
            val bidi = bidiLookup?.indexOf(chordStart = x, chordEnd = chordEnds.of(word))
            if (bidi != null) {
                at = bidi.coerceAtMost(lyrics.text.length)
                if (bidi == lyrics.text.length) isAttachedAtEnd = true
            } else if (lyrics.positions.isEmpty()) at = 0
            else {
                if (x >= rightEdge - 0.01) {
                    at = lyrics.text.length
                    if (lyricsEnd != null && isOverEndPadding(lyrics.source.spans, lyricsEnd, x)) isAttachedAtEnd = true
                } else if (!isOnNextGlyph) {
                    val nearest = if (isMonotone) {
                        val right = firstIndex(starts.size) { positions[starts[it]] >= x }
                        val left = if (right > 0) firstIndex(starts.size) { positions[starts[it]] >= positions[starts[right - 1]] } else -1
                        when {
                            left < 0 -> starts.getOrNull(right)
                            right == starts.size || abs(positions[starts[left]] - x) <= abs(positions[starts[right]] - x) -> starts[left]
                            else -> starts[right]
                        }
                    } else starts.minByOrNull { abs(positions[it] - x) }
                    nearest?.let { start ->
                        val position = positions[start]
                        val span = if (spansSorted) {
                            firstIndex(spans.size) { prefixMaxEnd[it] > position }.takeIf { it < spans.size && spans[it].start <= position }
                        } else spans.indexOfFirst { position >= it.start && position < it.end }.takeIf { it >= 0 }
                        val width = span?.let(columnWidthOf) ?: 1.0
                        if (abs(lyrics.positions[start] - x) <= width * 1.05 || lyrics.text.getOrNull(at) == ' ' && start == at + 1) at = start
                    }
                }
            }
            if (bidi == null) at = at.coerceAtLeast(previous)
            previous = at
            val chord = if (word in notes) note(word.text) else "[${rowChordName(word.text)}]"
            chordLefts[at] = minOf(chordLefts[at] ?: x, x)
            // A deque, since every chord past a right-to-left row's end goes in first at that one index.
            val atSameIndex = insertions.getOrPut(at) { ArrayDeque() }
            // A row read from the right reads the chord further right first: of two chords on one right-to-left letter, or
            // after the lyric's end, the one met later from the left goes in first.
            val isReadFromTheRight = lyrics.text.getOrNull(at)?.let { it.isLetterOrDigit() && !isStrongRtl(it.code) } != true
            if (bidi != null && isReadFromTheRight) atSameIndex.add(0, chord) else atSameIndex += chord
        }
        val unpadded = withoutBidiPadding(lyrics, insertions, chordLefts)
        snapToClusters(unpadded, insertions)
        var escaped = escaped(unpadded, lyrics.hasInlineChords)
        // A lyric printed a few columns in from the chord over it starts where that chord does, which is all its indent
        // says; written as it is, it would be sung after a pause of spaces. Two chords or more in the indent are played
        // before the words, so it is kept where they would otherwise run together.
        val indent = escaped.indexOfFirst { !it.isWhitespace() }
        if (indent > 0 && insertions.keys.count { it < indent } <= 1) {
            val moved = insertions.entries.sortedBy { it.key }.groupBy({ (it.key - indent).coerceAtLeast(0) }, { it.value })
            insertions.clear()
            moved.forEach { (at, values) -> insertions[at] = values.flatten().toMutableList() }
            escaped = escaped.substring(indent)
        }
        val merged = buildString {
            for (index in 0..escaped.length) {
                insertions[index]?.takeIf { it.isNotEmpty() }?.let { values ->
                    if (index == escaped.length && isNotEmpty() && last() != ' ' && !isAttachedAtEnd) append(' ')
                    append(values.joinToString(if (index == escaped.length) " " else ""))
                }
                if (index < escaped.length) append(escaped[index])
            }
        }
        // Inline conversion uses different offsets after insertion; convert those tokens in the merged string, but none
        // inside a chord that is set already (`[(G)]`, `[Bm7(b5)]`).
        val set = if (convertParentheses) ChordProDirectives.brackets(merged).map { it.range } else emptyList()
        val converted = if (convertParentheses) parentheses.replaceInOnePass(merged) { match ->
            val isSet = set.binarySearch { if (it.last < match.range.first) -1 else if (it.first > match.range.first) 1 else 0 } >= 0
            if (!isSet && chord(match.groupValues[1])) "[${chordName(match.groupValues[1])}]" else match.value
        } else merged
        return converted + closing.joinToString("") { " " + note(it.text) } + row?.annotation?.let { " " + ChordProLiteralText.escape(it) }.orEmpty()
    }

    /**
     * [insertions] into [text] moved off the inside of a cluster ([Graphemes]), where a chord would cut a syllable from
     * its marks, a conjunct in two, or an emoji apart: a chord over any column of a cluster, the second of a wide
     * character's two too, is sung on that cluster, so it goes before it, after the chords set there already.
     */
    private fun snapToClusters(text: String, insertions: MutableMap<Int, MutableList<String>>) {
        val inside = insertions.keys.filter { it in 1 until text.length && !Graphemes.isBoundary(text, it) }.sorted()
        for (at in inside) {
            val moved = insertions.remove(at) ?: continue
            insertions.getOrPut(Graphemes.clusterStart(text, at)) { ArrayDeque() } += moved
        }
    }

    /**
     * The lyric without the no-break spaces a layout pads a syllable with to make room for a wide chord, `to°°day` under
     * `Cmaj7 G`: a run of them that the chord before reaches into, or to within a space of, and that the next chord stands
     * in or starts right after holds no space of the words, so a word it cuts is joined back, and beside a space it adds
     * none. A no-break space that only separates words, `I°[G]come` in a table of a web page, has no chord reaching into it
     * and stays the space it is.
     */
    private fun withoutChordPadding(chords: Rendered, lyrics: Rendered): Rendered {
        if (lyrics.bidi != null || '\u00a0' !in lyrics.source.spans.joinToString("") { it.text }) return lyrics
        val noBreakSpaces = noBreakSpaces(lyrics)
        val isPadding = lyrics.text.indices.map { it in noBreakSpaces }
        val chordEnds = ChordRowEnds(chords)
        val placed = chordRow(chords)?.tokens.orEmpty().filter { rowChord(it.text) }
            .mapNotNull { word -> chords.positions.getOrNull(word.index)?.let { it to chordEnds.of(word) } }
        val dropped = mutableSetOf<Int>()
        var index = 0
        while (index < isPadding.size) {
            if (!isPadding[index]) { index++; continue }
            val first = index
            while (index < isPadding.size && isPadding[index]) index++
            val from = lyrics.positions[first]
            val to = lyrics.positions.getOrNull(index) ?: continue
            val size = lyrics.source.spans.firstOrNull { from >= it.start - 0.01 && from < it.end }?.size ?: continue
            val isPadded = placed.any { (start, _) -> start >= from - 0.01 && start <= to + size * PADDED_CHORD } &&
                placed.any { (start, end) -> start < from && end + size * CHORD_GAP > from }
            if (isPadded) dropped += first until index
        }
        if (dropped.isEmpty()) return lyrics
        val kept = lyrics.text.indices.filter { it !in dropped }
        return lyrics.copy(text = kept.map { lyrics.text[it] }.joinToString(""), positions = DoubleArray(kept.size) { lyrics.positions[kept[it]] })
    }

    /**
     * The lyric without the spaces read into a word where a layout set each syllable that carries a chord apart from the one
     * before, `józan` and `ság` drawn a little apart under `C` and `C/B`: a gap no glyph is drawn in, between two letters,
     * narrower than most of a space of the line (a quarter of an em where the line draws none), with a chord of the row
     * starting where the letter after it does. Two words drawn without a space glyph are set a whole space apart, so a
     * chord over the second keeps its break.
     */
    private fun withoutChordGaps(chords: Rendered, lyrics: Rendered): Rendered {
        if (lyrics.bidi != null) return lyrics
        val spans = lyrics.source.spans
        val starts = chordRow(chords)?.tokens.orEmpty().filter { rowChord(it.text) }.mapNotNull { chords.positions.getOrNull(it.index) }
        if (starts.isEmpty()) return lyrics
        val drawnSpaces = spans.filter { it.text.length == 1 && it.text.isBlank() }.map { it.end - it.start }.sorted()
        // Every gap is first measured against the widest space any span of the line could allow, so that a long line of
        // ordinary word spaces (all of a plain text's) is passed over without scanning its spans and chords once a gap.
        val widest = (drawnSpaces.getOrNull(drawnSpaces.size / 2) ?: ((spans.maxOfOrNull { it.size } ?: 0.0) * 0.25)) * WORD_SPACE
        val dropped = (1 until lyrics.text.length - 1).filter { index ->
            val text = lyrics.text
            if (text[index] != ' ' || !text[index - 1].isLetter() || !text[index + 1].isLetter()) return@filter false
            val from = lyrics.positions[index]
            val to = lyrics.positions[index + 1]
            if (to - from >= widest) return@filter false
            val size = spans.firstOrNull { to >= it.start - 0.01 && to < it.end }?.size ?: return@filter false
            val space = drawnSpaces.getOrNull(drawnSpaces.size / 2) ?: (size * 0.25)
            spans.none { from >= it.start - 0.01 && from < it.end - 0.01 } && to - from < space * WORD_SPACE &&
                starts.any { abs(it - to) <= size * CHORD_ANCHOR }
        }.toSet()
        if (dropped.isEmpty()) return lyrics
        val kept = lyrics.text.indices.filter { it !in dropped }
        return lyrics.copy(text = kept.map { lyrics.text[it] }.joinToString(""), positions = DoubleArray(kept.size) { lyrics.positions[kept[it]] })
    }

    /**
     * The text of a right-to-left row ([Rendered.bidi]) without the no-break spaces a layout pads a word with to make room
     * for the wide chord before the next chord set in it, `קט°°[C]נה`, with [insertions] moved onto what is left: a run
     * of them between two letters, a chord set on the letter after it and another before it in the row. A page that
     * spaces its words with no-break spaces too (`אין°[A]לי`, no plain space between two words of the row) pads only
     * where that chord reaches past the letter before the run, left into it ([chordLefts], each insertion's left edge): a
     * run no chord reaches into is a space between two words, and stays.
     * [withoutChordPadding] finds the same padding by where it is drawn, which a row written in its reading order over
     * its glyphs does not keep.
     */
    private fun withoutBidiPadding(lyrics: Rendered, insertions: MutableMap<Int, MutableList<String>>, chordLefts: Map<Int, Double>): String {
        val text = lyrics.text
        val raw = lyrics.source.spans.joinToString("") { it.text }.takeIf { lyrics.bidi != null && clean(it).trimEnd() == text } ?: return text
        val size = lyrics.source.spans.firstOrNull { it.text.isNotBlank() }?.size ?: 1.0
        // A row spacing its words with plain spaces sets its no-break spaces apart as padding; one spacing them with no-break
        // spaces too tells padding only by a chord reaching into it.
        val spacesWithPlainSpaces = (1 until raw.length - 1).any { raw[it] == ' ' && !raw[it - 1].isWhitespace() && !raw[it + 1].isWhitespace() }
        val dropped = mutableSetOf<Int>()
        // Walked along with the row, since a hostile one has a run and a chord at every other letter.
        val chordsAt = insertions.keys.sorted()
        var chordsBefore = 0
        var index = 0
        while (index < text.length) {
            if (raw[index] != '\u00a0') { index++; continue }
            val first = index
            while (index < text.length && raw[index] == '\u00a0') index++
            val isInWord = first > 0 && !raw[first - 1].isWhitespace() && index < text.length && !raw[index].isWhitespace()
            while (chordsBefore < chordsAt.size && chordsAt[chordsBefore] < first) chordsBefore++
            val before = chordsAt.getOrNull(chordsBefore - 1)
            // A chord ending flush with the letter before the run, as wide as the letters it hangs over, reaches no further.
            val isReachedInto = before != null && chordLefts.getValue(before) < lyrics.positions[first - 1] - size * REACH
            if (isInWord && insertions.containsKey(index) && before != null && (spacesWithPlainSpaces || isReachedInto)) dropped += first until index
        }
        if (dropped.isEmpty()) return text
        val droppedBefore = IntArray(text.length + 1)
        for (at in text.indices) droppedBefore[at + 1] = droppedBefore[at] + if (at in dropped) 1 else 0
        val moved = insertions.entries.associate { (at, values) -> at - droppedBefore[at.coerceIn(0, text.length)] to values }
        insertions.clear()
        insertions.putAll(moved)
        return text.filterIndexed { at, _ -> at !in dropped }
    }

    /** The characters of [lyrics] set as no-break spaces, which the reading cleaned to plain ones. */
    internal fun noBreakSpaces(lyrics: Rendered): Set<Int> = lyrics.text.indices.filterTo(mutableSetOf()) { index ->
        val position = lyrics.positions[index]
        // Glyphs set edge to edge overlap by a rounding, so the character is the last span starting at its position.
        lyrics.text[index] == ' ' && lyrics.source.spans.lastOrNull { position >= it.start - 0.01 && position < it.end }?.let { span ->
            val width = (span.end - span.start) / span.text.length.coerceAtLeast(1)
            span.text.getOrNull(((position - span.start) / width).roundToInt().coerceIn(0, span.text.length - 1)) == '\u00a0'
        } == true
    }

    /** Whether a chord at [x] past the lyric's last character, which ends at [end], stands over no-break spaces padding it. */
    private fun isOverEndPadding(spans: List<ChordSheet.Span>, end: Double, x: Double): Boolean {
        val padding = spans.filter { it.start >= end - 0.01 }.takeWhile { span -> span.text.isNotEmpty() && span.text.all { it == '\u00a0' } }
        return padding.isNotEmpty() && x <= padding.last().end + 0.01
    }

    /** Whether [position] is where a span of [starts] (sorted) begins, which only a glyph drawn on its own is exactly. */
    private fun isDrawnStart(starts: List<Double>, position: Double) =
        starts.getOrNull(firstIndex(starts.size) { starts[it] >= position - 0.001 })?.let { it <= position + 0.001 } == true

    /** Whether the cluster of [text] at [index] is of a script written in syllables a glyph each, which no European alphabet is. */
    private fun isOfWideSyllables(text: String, index: Int): Boolean {
        if (index !in text.indices) return false
        val start = Graphemes.clusterStart(text, index)
        val high = text[start]
        val low = text.getOrNull(start + 1)
        val codePoint = if (high.isHighSurrogate() && low != null && low.isLowSurrogate()) 0x10000 + ((high.code - 0xD800) shl 10) + (low.code - 0xDC00) else high.code
        return !isEuropeanAlphabet(codePoint)
    }

    /** The first true element of a monotone predicate, or the size when none matches. */
    internal inline fun firstIndex(size: Int, matches: (Int) -> Boolean): Int {
        var low = 0
        var high = size
        while (low < high) {
            val middle = low + (high - low) / 2
            if (matches(middle)) high = middle else low = middle + 1
        }
        return low
    }

    /** No row is played a hundred times. */
    private const val MOST_COUNT_DIGITS = 2

    /** How far before a glyph's start a chord still stands on it, as a share of the lyric's type size: far less than any glyph is wide. */
    private const val GLYPH_ROUNDING = 0.01

    /** How far before its end a wide glyph's chord is the next glyph's, as a share of its width. */
    private const val GLYPH_END = 0.3

    /**
     * How wide a glyph of a script written in syllables is wide, as a share of the lyric's type size: an Indic syllable or
     * a CJK character is, a lone vowel or a punctuation mark of those scripts is not.
     */
    private const val WIDE_GLYPH = 0.5

    /** How far past a run of no-break spaces a chord may start and still be the one it pads for, as a share of the lyric's type size. */
    private const val PADDED_CHORD = 0.25

    /** The least room a layout leaves between two chords of a row, as a share of the lyric's type size: about a space. */
    private const val CHORD_GAP = 0.3

    /** How much of a space of the line a gap in a word under a chord stays below: a word space is drawn about whole. */
    private const val WORD_SPACE = 0.8

    /** How far from a syllable's first glyph a chord set on it may start, as a share of the lyric's type size. */
    private const val CHORD_ANCHOR = 0.05

    /**
     * How far past a right-to-left letter's left edge a chord must reach to reach into the no-break spaces after it, as a
     * share of the lyric's type size: a rounding, since a chord exactly as wide as its word ends on that edge.
     */
    private const val REACH = 0.01
}
