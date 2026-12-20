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
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.syntax.ChordProContinuations
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProMarkup
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary
import com.pandulapeter.campfire.chordpro.syntax.MarkupSymbols

/**
 * The words of a lyric line typed where the line is written, as the editor's Visual pane types them: a range of the
 * line's words ([ChordProLine.Lyrics.text], markup taken out) replaced, a line split where a line break is typed, and a
 * line joined to the one above it. Lines are named as [ChordProLyricChords] names them.
 *
 * Every chord stays over its letters ([positionAfterEdit]): one after the edit moves with the text, one whose letters
 * are taken stays where they were, and words typed where a chord stands go before it, so a word typed up to a chord's
 * syllable never takes the chord. The markup tags and the character references of the line are kept: a tag is never
 * taken out with the words around it, and words typed where a formatted run ends are formatted with it, while words
 * typed where one starts are not.
 */
public object ChordProLyricWords {

    /**
     * Where a chord (or anything else standing before the character at [position] of a line's words) stands once the
     * words from [start] until [end] are replaced by [inserted] characters: where it was before the edit, moved by as many
     * characters as the edit adds or takes after it, and at [start] where its own letters are taken.
     */
    public fun positionAfterEdit(position: Int, start: Int, end: Int, inserted: Int): Int = when {
        position < start -> position
        position >= end -> position - (end - start) + inserted
        else -> start
    }

    /**
     * [lyrics] with its words from [start] until [end] replaced by [words] (no line break), its chords and formatting
     * moved with the text ([positionAfterEdit]), as [withWordsEdited] writes it; a chord standing at [start] kept before
     * the words where [isAfterChords].
     */
    public fun lyricsEdited(lyrics: ChordProLine.Lyrics, start: Int, end: Int, words: String, isAfterChords: Boolean = false): ChordProLine.Lyrics {
        val from = start.coerceIn(0, lyrics.text.length)
        val to = end.coerceIn(from, lyrics.text.length)
        val moved = { position: Int -> positionAfterEdit(position, from, to, words.length) }
        return lyrics.copy(
            text = lyrics.text.replaceRange(from, to, words),
            chords = lyrics.chords.map { if (isAfterChords && it.position == from) it else it.copy(position = moved(it.position)) },
            formatting = lyrics.formatting.map { it.copy(start = moved(it.start), end = moved(it.end)) }.filter { it.end > it.start },
        )
    }

    /**
     * [text] with the words from [start] until [end] of the line [line] replaced by [words]. A line break in [words]
     * splits the line there, the chords after it going to the new line with their letters. The words are written so that
     * every line reads them back as typed and stays a lyric line ([ChordProTypedWords]): brackets typed are left out,
     * since they would write a chord. A chord standing at [start] follows the words, unless they were typed after it
     * ([isAfterChords]).
     */
    public fun withWordsEdited(text: String, line: Int, start: Int, end: Int, words: String, isAfterChords: Boolean = false): String {
        val lines = ChordProLines.splitLines(text)
        val raw = lines.getOrNull(line) ?: return text
        val edited = editedRaw(raw, start, end, words.replace("\r\n", "\n").replace('\r', '\n'), isAfterChords)
        if (edited == raw) return text
        return ChordProLines.joinLines(lines.subList(0, line) + edited.split('\n').map(ChordProTypedWords::keptLyric) + lines.subList(line + 1, lines.size), text)
    }

    /**
     * [text] with the line [line] joined to the end of the line above it, as a line break taken out; where a blank line
     * stands above (a stanza gap), that blank line taken out alone. Refused (the text given back) where either is no
     * lyric line written on one line (a directive, a `#` line, a tab's, a grid's, or another program's line, one going on
     * in the next), and for a line of no words, whose chords would land at the end of the line above: it is removed
     * whole instead (`ChordProBlockLines.withLineRemoved`).
     */
    public fun withLineJoined(text: String, line: Int): String {
        val lines = ChordProLines.splitLines(text)
        if (line !in 1..lines.lastIndex) return text
        val scanned = ChordProLineScanner.scan(lines).drop(line - 1).take(2).toList()
        if (scanned.any { !isLyricLine(it) } || ChordProParser.parseLyrics(lines[line]).text.isBlank()) return text
        if (lines[line - 1].isBlank()) return ChordProLines.joinLines(lines.subList(0, line - 1) + lines.subList(line, lines.size), text)
        return ChordProLines.joinLines(lines.subList(0, line - 1) + (lines[line - 1] + lines[line]) + lines.subList(line + 1, lines.size), text)
    }

    /**
     * [text] with the lyric line written from the line [line] over several (each but the last ending in a backslash)
     * written on that one line, as it reads: so an edit of its words or chords, which every writer makes on one written
     * line, starts from the line it edits. The text given back where the line is written on one, or is no lyric line.
     */
    public fun withLineUnbroken(text: String, line: Int): String {
        val lines = ChordProLines.splitLines(text)
        if (lines.getOrNull(line)?.endsWith(ChordProContinuations.MARKER) != true) return text
        val read = ChordProLineScanner.read(text).firstOrNull { it.index >= line }?.takeIf { it.index == line && it.writtenLines.size > 1 } ?: return text
        if (read.isSourceComment || read.directive != null || read.isDelegated) return text
        val mode = read.environment?.substringBefore('-')
        if (mode == ChordProVocabulary.TAB || mode == ChordProVocabulary.GRID) return text
        return ChordProLines.joinLines(lines.subList(0, line) + read.raw + lines.subList(line + read.writtenLines.size, lines.size), text)
    }

    /**
     * Where the words from [start] until [end] of the lyric line [line] of [text] are written, as offsets into [text]: from
     * the first of their characters (or character references) that is no space to the last one's end, brackets and tags
     * among them included, those before the first and after the last left out but for tags closing or opening a run
     * the stretch would otherwise cut, so that markup written around it nests with every tag in the line. So markup
     * written over that stretch sets just those words, and tags set right around it are found there by whoever takes them
     * off. Null where the range holds no such character, or the line is no lyric line written on one line.
     */
    public fun writtenRangeOf(text: String, line: Int, start: Int, end: Int): IntRange? {
        val scanned = ChordProLineScanner.scan(ChordProLines.splitLines(text)).drop(line).firstOrNull() ?: return null
        if (!isLyricLine(scanned)) return null
        val raw = scanned.raw
        val lineStart = ChordProLines.lineStartOffsets(text).getOrNull(line) ?: return null
        val lyric = StringBuilder()
        val rawIndices = mutableListOf<Int>()
        var consumed = 0
        (ChordProDirectives.brackets(raw).map { it.range } + listOf(raw.length..<raw.length)).forEach { bracket ->
            for (index in consumed until bracket.first) {
                lyric.append(raw[index])
                rawIndices += index
            }
            consumed = bracket.last + 1
        }
        val written = lyric.toString()
        val stripped = ChordProMarkup.strip(written)
        val pieces = mutableListOf<WrittenPiece>()
        var index = 0
        while (index < written.length) {
            val entity = if (written[index] == '&') MarkupSymbols.entityAt(written, index) else null
            val tag = if (entity == null && written[index] == '<') ChordProMarkup.tagAt(written, index) else null
            val length = entity?.second ?: tag?.length ?: 1
            val isWord = tag == null && (entity != null || !written[index].isWhitespace()) && stripped.offsetOf(index) in start until end
            pieces += WrittenPiece(index, length, tag, isWord)
            index += length
        }
        var first = pieces.indexOfFirst { it.isWord }.takeIf { it >= 0 } ?: return null
        var last = pieces.indexOfLast { it.isWord }
        // A run opened inside the stretch and closed right after it (or closed inside and opened right before) is taken
        // whole, or markup around the stretch would cross its tags.
        val open = mutableListOf<String>()
        val unopened = mutableListOf<String>()
        for (piece in pieces.subList(first, last + 1)) {
            val tag = piece.tag?.takeUnless { it.isSelfClosing } ?: continue
            if (!tag.isClosing) open += tag.name else if (!open.remove(tag.name)) unopened += tag.name
        }
        while (open.isNotEmpty() && pieces.getOrNull(last + 1)?.tag != null) {
            val tag = pieces[++last].tag!!
            if (tag.isClosing) open.remove(tag.name) else if (!tag.isSelfClosing) open += tag.name
        }
        while (unopened.isNotEmpty() && pieces.getOrNull(first - 1)?.tag != null) {
            val tag = pieces[--first].tag!!
            if (!tag.isClosing && !tag.isSelfClosing) unopened.remove(tag.name) else if (tag.isClosing) unopened += tag.name
        }
        val lastPiece = pieces[last]
        return lineStart + rawIndices[pieces[first].index]..lineStart + rawIndices[lastPiece.index + lastPiece.length - 1]
    }

    /** A character, character reference, or [tag] of a lyric line with its brackets taken out, at [index]; [isWord] where it is one of the words asked for. */
    private class WrittenPiece(val index: Int, val length: Int, val tag: ChordProMarkup.Tag?, val isWord: Boolean)

    /** Whether [line] is a line of lyrics (or a blank one) written on one line, as the parser reads it. */
    private fun isLyricLine(line: ChordProLineScanner.ScannedLine): Boolean {
        val mode = line.environment?.substringBefore('-')
        return !line.isSourceComment && line.directive == null && !line.isDelegated && mode != ChordProVocabulary.TAB && mode != ChordProVocabulary.GRID &&
            !line.raw.endsWith(ChordProContinuations.MARKER)
    }

    /**
     * [raw] with the words from [start] until [end] replaced by [words]. The line is read as the parser reads it: its
     * brackets taken out, then its markup. Every character, character reference, or tag of what is left is a piece
     * standing at a place in the words; the pieces of the range go, never a tag but one whose characters all do, and the words are written where the
     * last of them ended, else before the first piece at or after [start], so the brackets standing there follow them,
     * or go before them where [isAfterChords].
     */
    private fun editedRaw(raw: String, start: Int, end: Int, words: String, isAfterChords: Boolean): String {
        val lyric = StringBuilder()
        val brackets = mutableListOf<Pair<Int, String>>()
        var consumed = 0
        ChordProDirectives.brackets(raw).forEach { bracket ->
            lyric.append(raw, consumed, bracket.range.first)
            brackets += lyric.length to raw.substring(bracket.range)
            consumed = bracket.range.last + 1
        }
        lyric.append(raw, consumed, raw.length)
        val written = lyric.toString()
        val stripped = ChordProMarkup.strip(written)
        val from = start.coerceIn(0, stripped.text.length)
        val to = end.coerceIn(from, stripped.text.length)
        val isTaken = BooleanArray(written.length)
        var firstAfter = -1
        var lastTakenEnd = -1
        var index = 0
        while (index < written.length) {
            val entity = if (written[index] == '&') MarkupSymbols.entityAt(written, index) else null
            val tag = if (entity == null && written[index] == '<') ChordProMarkup.tagAt(written, index) else null
            val length = entity?.second ?: tag?.length ?: 1
            val offset = stripped.offsetOf(index)
            if (firstAfter < 0 && offset >= from) firstAfter = index
            // A tag that writes characters (a `<br>`'s space, a symbol) goes with them where the edit takes them all.
            val isTakenTag = tag != null && stripped.producedBy(index)?.let { it.first >= from && it.last < to } == true
            if ((tag == null && offset in from until to) || isTakenTag) {
                for (taken in index until index + length) isTaken[taken] = true
                lastTakenEnd = index + length
            }
            index += length
        }
        val at = when {
            lastTakenEnd >= 0 -> lastTakenEnd
            firstAfter >= 0 -> firstAfter
            else -> written.length
        }
        val typed = ChordProTypedWords.written(written, isTaken, at, words)
        val result = StringBuilder()
        var next = 0
        for (place in 0..written.length) {
            if (place == at && !isAfterChords) result.append(typed.words)
            while (next < brackets.size && brackets[next].first == place) result.append(brackets[next++].second)
            if (place == at && isAfterChords) result.append(typed.words)
            if (place < written.length && !isTaken[place]) {
                if (place in typed.escaped) result.append(ChordProTypedWords.referenceOf(written[place])) else result.append(written[place])
            }
        }
        return result.toString()
    }
}
