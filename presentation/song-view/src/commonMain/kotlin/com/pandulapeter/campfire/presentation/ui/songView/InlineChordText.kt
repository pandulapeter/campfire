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

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.language.isStrongRtl
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.localization.isolatedLeftToRight
import com.pandulapeter.campfire.presentation.ui.songLayout.BREAK_OPPORTUNITY
import com.pandulapeter.campfire.presentation.ui.songLayout.PADDING
import com.pandulapeter.campfire.presentation.ui.songLayout.bidiMarkFor
import com.pandulapeter.campfire.presentation.ui.songLayout.codePointAt
import com.pandulapeter.campfire.presentation.ui.songLayout.directionOf

/**
 * A lyric line with its chords written into it: its [text], the characters of it each of the line's chords takes
 * ([chordRanges]), and the [pieces] of its words, one before each chord in the order they are written in and one after the
 * last, an empty one where two chords stand together.
 */
internal class InlineChordText(val line: ChordProLine.Lyrics, val text: AnnotatedString, val chordRanges: List<IntRange>, val pieces: List<Piece>) {

    /** The words from [from] until [until] of the line, drawn from [start] of the text. */
    class Piece(val from: Int, val until: Int, val start: Int) {

        val end get() = start + until - from
    }

    /** The text as the words sung on the line are placed in it. */
    val sungText = SungText(length = text.length, chordStarts = chordRanges.map { it.first })
}

/**
 * The line as [withChordsInline] writes it, set as it is drawn: each chord in the colour [colorOf] gives it, the words
 * in the line's own markup, which skips the chords it reaches over. A chord never breaks between two rows, and in a line
 * holding right-to-left letters, or read from the right ([isRightToLeft]), it is isolated, since music reads from the left
 * and the sharp of a `G#` would otherwise be drawn on its other side. An isolate takes the paragraph's direction between
 * words of the other one, so a mark of the direction of the word the chord stands before (or after, at the line's end)
 * keeps it on that word's side.
 *
 * With [hasBackgrounds] a chord is set as its name between two no-break spaces instead, the room its background takes
 * where its brackets were, and its name is left out of the drawn text, which [inlineChordBackgrounds] draws over it.
 */
internal fun ChordProLine.Lyrics.inlineChordText(background: Color, isRightToLeft: Boolean, hasBackgrounds: Boolean = false, colorOf: (ChordProLine.Lyrics.Chord) -> Color): InlineChordText {
    val isolatesChords = isRightToLeft || text.any { isStrongRtl(it.code) }
    val spans = formattingSpans(formatting, background)
    val chordRanges = Array(chords.size) { IntRange.EMPTY }
    val pieces = mutableListOf<InlineChordText.Piece>()
    val paragraphDirection = if (isRightToLeft) WritingDirection.RIGHT_TO_LEFT else WritingDirection.LEFT_TO_RIGHT
    val nextDirections = if (isolatesChords) text.directionsFromEach() else emptyList()
    val lastDirection = if (isolatesChords) text.indices.reversed().firstNotNullOfOrNull { directionOf(text.codePointAt(it)) } else null
    val text = AnnotatedString.Builder().apply {
        forEachInlinePiece(
            onWords = { from, until, isBeforeMark ->
                pieces += InlineChordText.Piece(from = from, until = until, start = length)
                val shift = length - from
                val words = text.substring(from, until)
                // A mark says what the row repeats or how it ends, which on a row of its own it no longer would.
                append(if (isBeforeMark) words.trimEnd().padEnd(words.length, PADDING) else words)
                spans.forEach { span ->
                    val start = maxOf(span.start, from)
                    val end = minOf(span.end, until)
                    if (start < end) addStyle(span.item, start + shift, end + shift)
                }
            },
            onChord = { index, written, wordsStart, isBeforeWords ->
                val chord = chords[index]
                val nextDirection = nextDirections.getOrNull(wordsStart)
                nextDirection?.let { bidiMarkFor(it, paragraphDirection) }?.let(::append)
                val start = length
                val isOnBackground = hasBackgrounds && hasChordBackground(chord)
                val drawn = if (isOnBackground) "$PADDING${chord.name}$PADDING" else written
                val unbroken = if (chord.isAnnotation) drawn else drawn.replace(BREAKABLE) { it.value + WORD_JOINER }
                append(if (isolatesChords) unbroken.isolatedLeftToRight() else unbroken)
                addStyle(
                    style = SpanStyle(
                        color = if (isOnBackground) Color.Transparent else colorOf(chord),
                        fontWeight = if (chord.isAnnotation) null else FontWeight.Bold,
                        // Upright, as over the words: a slanted bar line reads as a slash.
                        fontStyle = if (chord.isAnnotation && !chord.isMark) FontStyle.Italic else null,
                    ),
                    start = start,
                    end = length,
                )
                chordRanges[index] = start until length
                if (nextDirection == null) lastDirection?.let { bidiMarkFor(it, paragraphDirection) }?.let(::append)
                if (!chord.isMark && isBrokenFromChord(text, wordsStart, isBeforeWords)) {
                    append(WORD_JOINER)
                } else if (isOnBackground && !isBeforeWords) {
                    // The no-break spaces would hold a row of nothing but chords together, where brackets let it break.
                    append(BREAK_OPPORTUNITY)
                }
            },
        )
    }.toAnnotatedString()
    return InlineChordText(line = this, text = text, chordRanges = chordRanges.asList(), pieces = pieces)
}

/**
 * The line with each chord written into it in brackets, where it sits: "[Am]There is a [C]house". A chord row's mark is
 * written as the file has it, over the blank it left in the text: "[G] [C] x4".
 */
internal fun ChordProLine.Lyrics.withChordsInline() = buildString {
    forEachInlinePiece(
        onWords = { from, until, _ -> append(text, from, until) },
        onChord = { _, written, _, _ -> append(written) },
    )
}

/**
 * Whether a row could end between a chord and the word it is played on, which goes on (or starts) at [wordsStart] of
 * [text]: a row may break after the chord's closing bracket before anything but a letter or a digit (a `(` or a `¿`), and
 * before the letters of the scripts written without spaces. Of several chords in a row ([isBeforeWords] false) only
 * those inside a word are held together, since a row of nothing but chords has to break somewhere.
 */
private fun isBrokenFromChord(text: String, wordsStart: Int, isBeforeWords: Boolean): Boolean {
    val next = text.getOrNull(wordsStart)?.takeIf { !it.isWhitespace() } ?: return false
    if (!isBeforeWords) return text.getOrNull(wordsStart - 1)?.isWhitespace() == false
    return !next.isLetterOrDigit() || next in HANGUL_JAMO || next >= FIRST_IDEOGRAPHIC
}

/** For each place in this text, and its end, the direction of the first letter or digit from there on, null where none follows. */
private fun String.directionsFromEach(): List<WritingDirection?> {
    val directions = arrayOfNulls<WritingDirection>(length + 1)
    for (index in indices.reversed()) directions[index] = directionOf(codePointAt(index)) ?: directions[index + 1]
    return directions.asList()
}

/**
 * Hands over the line in the order it is written in: its words by their characters in the text, and whether a mark comes
 * next; its chords by their index, as written, with where the words after them start and whether those come next.
 */
private inline fun ChordProLine.Lyrics.forEachInlinePiece(
    onWords: (from: Int, until: Int, isBeforeMark: Boolean) -> Unit,
    onChord: (index: Int, written: String, wordsStart: Int, isBeforeWords: Boolean) -> Unit,
) {
    var start = 0
    val ordered = chords.withIndex().sortedBy { it.value.position }
    ordered.forEachIndexed { place, (index, chord) ->
        val position = chord.position.coerceIn(start, text.length)
        onWords(start, position, chord.isMark)
        start = if (chord.isMark) minOf(position + chord.name.length, text.length) else position
        val isBeforeWords = ordered.getOrNull(place + 1)?.let { it.value.position > start } != false
        onChord(index, if (chord.isMark) chord.name else "[${chord.name}]", start, isBeforeWords)
    }
    onWords(start, text.length, false)
}

/**
 * What a row may be broken after inside a chord's name: the slash of a `D/F#`, the minus of a `C-7` (a dash too), the mark
 * of a `C!7`, a bar, and the first of two brackets, `C7(♭9)(♯13)`.
 */
private val BREAKABLE = Regex("[/!?|\u2013\u2014-]|\\)(?=\\()")

/** The letters Korean syllables are spelled out in, broken between as ideographs are. */
private val HANGUL_JAMO = '\u1100'..'\u11FF'

/** From here on come the scripts of Chinese, Japanese, and Korean, which a row may break before any letter of. */
private const val FIRST_IDEOGRAPHIC = '\u2E80'

/** Drawn as nothing, and never broken at. */
private const val WORD_JOINER = '\u2060'
