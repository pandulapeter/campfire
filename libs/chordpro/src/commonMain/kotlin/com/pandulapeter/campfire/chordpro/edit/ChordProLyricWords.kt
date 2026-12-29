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
import com.pandulapeter.campfire.chordpro.grid.SongBlockEdit
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.syntax.ChordProContinuations
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProMarkup
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary
import com.pandulapeter.campfire.chordpro.syntax.MarkupSymbols
import com.pandulapeter.campfire.chordpro.text.Graphemes

/**
 * The words of a lyric line typed where the line is written, as the editor's Visual pane types them: a range of the
 * line's words ([ChordProLine.Lyrics.text], markup taken out) replaced ([ChordProLyricEdit]), a line split where a line break is typed, and a
 * line joined to the one above it. The strokes drawn on a line stay on their letters with its chords. Lines are named as [ChordProLyricChords] names them.
 *
 * Every chord stays over its letters ([positionAfterEdit]): one after the edit moves with the text, one whose letters
 * are taken stays where they were, and words typed where a chord stands go before it, so a word typed up to a chord's
 * syllable never takes the chord, unless they were typed after it ([ChordProLyricEdit.chordsBefore]). The markup tags and the character references of the line are kept: a tag is never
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

    /** [lyrics] (its marks, if any, among its words) with [edit] made, no line break in its words, as [withWordsEdited] writes it. */
    public fun lyricsEdited(lyrics: ChordProLine.Lyrics, edit: ChordProLyricEdit): ChordProLine.Lyrics {
        val from = edit.start.coerceIn(0, lyrics.text.length)
        val to = edit.end.coerceIn(from, lyrics.text.length)
        val moved = { position: Int -> positionAfterEdit(position, from, to, edit.words.length) }
        val before = edit.chordsBefore ?: lyrics.chords.count { it.position < to }
        val movedChord = { index: Int -> lyrics.chords[index].position.let { if (index < before) minOf(it, from) else moved(it) } }
        val text = lyrics.text.replaceRange(from, to, edit.words)
        val chords = lyrics.chords.take(before).mapIndexed { index, chord -> chord.copy(position = movedChord(index)) } +
            edit.chords.map { ChordProLine.Lyrics.Chord(position = from + it.position, name = it.name, isAnnotation = false) } +
            lyrics.chords.drop(before).mapIndexed { index, chord -> chord.copy(position = movedChord(before + index)) }
        return lyrics.copy(
            marks = lyrics.marks.map { with(LyricMarkLines) { it.placed(moved) } },
            text = text,
            // A mark typed after a chord joins the letter before it, which the chord then stands over, as the parser reads it.
            chords = chords.map { it.copy(position = Graphemes.clusterStart(text, it.position)) },
            formatting = lyrics.formatting.map { it.copy(start = moved(it.start), end = moved(it.end)) }.filter { it.end > it.start },
            pictures = lyrics.pictures.map { picture ->
                val chordsAfter = lyrics.chords.indices.filter { index ->
                    lyrics.chords[index].position.let { it > picture.position || (it == picture.position && picture.isBeforeChords) }
                }
                // Words typed after a chord that is written after the picture leave the picture where it is.
                val isBeforeWords = picture.position == from && chordsAfter.any { it < before && lyrics.chords[it].position == from }
                val position = if (isBeforeWords) from else moved(picture.position)
                picture.copy(position = position, isBeforeChords = chordsAfter.any { movedChord(it) == position })
            },
        )
    }

    /**
     * [text] with [edit] made of the line [line]. A line break in its words splits the line there, the chords after it
     * going to the new line with their letters. The words are written so that every line reads them back as typed and
     * stays a lyric line ([ChordProTypedWords]).
     */
    public fun withWordsEdited(text: String, line: Int, edit: ChordProLyricEdit): String = wordsEdited(text, line, edit).text

    /** [withWordsEdited], naming in [SongBlockEdit.lines] the line [line] and those split from it: each stands under its own strokes. */
    public fun wordsEdited(text: String, line: Int, edit: ChordProLyricEdit): SongBlockEdit {
        val lines = ChordProLines.splitLines(text)
        val raw = lines.getOrNull(line) ?: return SongBlockEdit(text)
        val edited = editedRaw(raw, edit)
        if (edited == raw) return SongBlockEdit(text, lines = listOf(line))
        val first = LyricMarkLines.startOf(lines, line)
        val words = edited.split('\n').map(ChordProTypedWords::keptLyric)
        val strokes = if (first == line) {
            emptyList()
        } else {
            val length = ChordProParser.parseLyrics(raw).text.length
            val from = edit.start.coerceIn(0, length)
            LyricMarkLines.edited(lines.subList(first, line), start = from, end = edit.end.coerceIn(from, length), words = edit.words)
        }
        val written = mutableListOf<String>()
        val places = words.mapIndexed { index, line ->
            written += strokes.getOrNull(index).orEmpty()
            written += line
            first + written.lastIndex
        }
        return SongBlockEdit(ChordProLines.joinLines(lines.subList(0, first) + written + lines.subList(line + 1, lines.size), text), lines = places)
    }

    /** [words] with [chords] among them as a line of its own is written, each line of them where they hold line breaks. */
    public fun written(words: String, chords: List<ChordProLyricEdit.Chord>): List<String> =
        editedRaw(raw = "", ChordProLyricEdit(start = 0, end = 0, words = words, chords = chords)).split('\n').map(ChordProTypedWords::keptLyric)

    /**
     * [text] with the line [line] joined to the end of the line above it, as a line break taken out; where a blank line
     * stands above (a stanza gap), that blank line taken out alone. A line above written over several is written on one, as
     * it reads. Refused (the text given back) where either is no lyric line (a directive, a `#` line, a tab's, a grid's, or
     * another program's line), where the line joined is written over several or is part of the line above already, and for a
     * line of no words, whose chords would land at the end of the line above: it is removed whole instead
     * (`ChordProBlockLines.withLineRemoved`).
     */
    public fun withLineJoined(text: String, line: Int): String = lineJoined(text, line).text

    /** [withLineJoined], naming the line joined in [SongBlockEdit.lines], none where it is refused. */
    public fun lineJoined(text: String, line: Int): SongBlockEdit {
        val refused = SongBlockEdit(text)
        val lines = ChordProLines.splitLines(text)
        if (line !in lines.indices) return refused
        val first = LyricMarkLines.startOf(lines, line)
        val read = ChordProLineScanner.read(lines).takeWhile { it.index <= line }.toList()
        val above = read.lastOrNull { it.index < first }?.takeIf { it.index + it.writtenLines.size == first } ?: return refused
        val joined = read.last().takeIf { it.index == line && it.writtenLines.size == 1 } ?: return refused
        if (!isLyricLine(above) || !isLyricLine(joined) || ChordProParser.parseLyrics(joined.raw).text.isBlank()) return refused
        if (above.raw.isBlank()) return SongBlockEdit(ChordProLines.joinLines(lines.subList(0, above.index) + lines.subList(first, lines.size), text), lines = listOf(line - above.writtenLines.size))
        val strokes = LyricMarkLines.edited(lines.subList(first, line), start = 0, end = 0, words = " ".repeat(ChordProParser.parseLyrics(above.raw).text.length)).single()
        val firstAbove = LyricMarkLines.startOf(lines, above.index)
        val strokesAbove = lines.subList(firstAbove, above.index).map(LyricMarkLines::withLineJoined)
        val start = if (']' in joined.raw) ChordProTypedWords.withOpenBracketsWritten(above.raw) else above.raw
        return SongBlockEdit(
            text = ChordProLines.joinLines(lines.subList(0, firstAbove) + strokesAbove + strokes + (start + joined.raw) + lines.subList(line + 1, lines.size), text),
            lines = listOf(above.index + strokes.size),
        )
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
     * [raw] with [edit] made. The line is read as the parser reads it: its brackets taken out, then its markup. Every
     * character, character reference, or tag of what is left is a piece standing at a place in the words; the pieces of
     * the range go, never a tag but one whose characters all do, and the words are written where the last of them ended,
     * else before the first piece at or after the range's start, but never before a chord they go after
     * ([ChordProLyricEdit.chordsBefore]).
     */
    private fun editedRaw(raw: String, edit: ChordProLyricEdit): String {
        val lyric = StringBuilder()
        val brackets = mutableListOf<WrittenBracket>()
        var consumed = 0
        ChordProDirectives.brackets(raw).forEach { bracket ->
            lyric.append(raw, consumed, bracket.range.first)
            brackets += WrittenBracket(lyric.length, raw.substring(bracket.range), isChord = ChordProMarkup.bracketText(bracket.content).isNotEmpty())
            consumed = bracket.range.last + 1
        }
        lyric.append(raw, consumed, raw.length)
        val written = lyric.toString()
        val stripped = ChordProMarkup.strip(written)
        val from = edit.start.coerceIn(0, stripped.text.length)
        val to = edit.end.coerceIn(from, stripped.text.length)
        val isTaken = BooleanArray(written.length)
        val isInTag = BooleanArray(written.length)
        var firstAfter = -1
        var lastTakenEnd = -1
        var index = 0
        while (index < written.length) {
            val entity = if (written[index] == '&') MarkupSymbols.entityAt(written, index) else null
            val tag = if (entity == null && written[index] == '<') ChordProMarkup.tagAt(written, index) else null
            val length = entity?.second ?: tag?.length ?: 1
            if (tag != null) isInTag.fill(true, index, index + length)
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
        val place = when {
            lastTakenEnd >= 0 -> lastTakenEnd
            firstAfter >= 0 -> firstAfter
            else -> written.length
        }
        val before = maxOf(
            brackets.count { it.at < place },
            brackets.indices.filter { brackets[it].isChord }.let { chords -> chords.getOrNull(minOf(edit.chordsBefore ?: 0, chords.size) - 1)?.plus(1) } ?: 0,
        )
        val at = maxOf(place, brackets.getOrNull(before - 1)?.at ?: 0)
        val typed = ChordProTypedWords.written(written, isTaken, at, edit.words)
        val result = StringBuilder()
        var next = 0
        for (piece in 0..written.length) {
            while (next < before && brackets[next].at == piece) result.append(brackets[next++].raw)
            if (piece == at) {
                typed.characters.forEachIndexed { position, character ->
                    edit.chords.forEach { if (it.position == position) result.append('[').append(it.name).append(']') }
                    result.append(character)
                }
                edit.chords.forEach { if (it.position >= typed.characters.size) result.append('[').append(it.name).append(']') }
            }
            while (next < brackets.size && brackets[next].at == piece) result.append(brackets[next++].raw)
            if (piece < written.length && !isTaken[piece]) {
                // A bracket nothing closes is a character of the words, which a chord written after it would close.
                val isClosedByChord = written[piece] == '[' && !isInTag[piece] && piece < at && edit.chords.isNotEmpty()
                if (piece in typed.escaped || isClosedByChord) result.append(ChordProTypedWords.referenceOf(written[piece])) else result.append(written[piece])
            }
        }
        return result.toString()
    }

    /** A bracket of a written line as it is written ([raw]), standing before the character [at] of the line without its brackets; [isChord] where the parser reads a chord or an annotation in it. */
    private class WrittenBracket(val at: Int, val raw: String, val isChord: Boolean)
}
