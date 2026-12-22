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
import com.pandulapeter.campfire.chordpro.language.isStrongRtl
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.localization.isolatedLeftToRight

/** A lyric line with its chords written into it: its [text], and the characters of it each of the line's chords takes ([chordRanges]). */
internal class InlineChordText(val text: AnnotatedString, val chordRanges: List<IntRange>) {

    /** The text as the words sung on the line are placed in it. */
    val sungText = SungText(length = text.length, chordStarts = chordRanges.map { it.first })
}

/**
 * The line as [withChordsInline] writes it, set as it is drawn: each chord in the colour [colorOf] gives it, the words
 * in the line's own markup, which skips the chords it reaches over. A chord never breaks between two rows, and in a line
 * holding right-to-left letters, or read from the right ([isRightToLeft]), it is isolated, since music reads from the left
 * and the sharp of a `G#` would otherwise be drawn on its other side.
 */
internal fun ChordProLine.Lyrics.inlineChordText(background: Color, isRightToLeft: Boolean, colorOf: (ChordProLine.Lyrics.Chord) -> Color): InlineChordText {
    val isolatesChords = isRightToLeft || text.any { isStrongRtl(it.code) }
    val spans = formattingSpans(formatting, background)
    val chordRanges = Array(chords.size) { IntRange.EMPTY }
    val text = AnnotatedString.Builder().apply {
        forEachInlinePiece(
            onWords = { from, until ->
                val shift = length - from
                append(text, from, until)
                spans.forEach { span ->
                    val start = maxOf(span.start, from)
                    val end = minOf(span.end, until)
                    if (start < end) addStyle(span.item, start + shift, end + shift)
                }
            },
            onChord = { index, written ->
                val chord = chords[index]
                val start = length
                val unbroken = if (chord.isAnnotation) written else written.replace(BREAKABLE) { it.value + WORD_JOINER }
                append(if (isolatesChords) unbroken.isolatedLeftToRight() else unbroken)
                addStyle(
                    style = SpanStyle(
                        color = colorOf(chord),
                        fontWeight = if (chord.isAnnotation) null else FontWeight.Bold,
                        // Upright, as over the words: a slanted bar line reads as a slash.
                        fontStyle = if (chord.isAnnotation && !chord.isMark) FontStyle.Italic else null,
                    ),
                    start = start,
                    end = length,
                )
                chordRanges[index] = start until length
            },
        )
    }.toAnnotatedString()
    return InlineChordText(text = text, chordRanges = chordRanges.asList())
}

/**
 * The line with each chord written into it in brackets, where it sits: "[Am]There is a [C]house". A chord row's mark is
 * written as the file has it, over the blank it left in the text: "[G] [C] x4".
 */
internal fun ChordProLine.Lyrics.withChordsInline() = buildString {
    forEachInlinePiece(
        onWords = { from, until -> append(text, from, until) },
        onChord = { _, written -> append(written) },
    )
}

/** Hands over the line in the order it is written in: its words by their characters in the text, its chords by their index, as written. */
private inline fun ChordProLine.Lyrics.forEachInlinePiece(onWords: (from: Int, until: Int) -> Unit, onChord: (index: Int, written: String) -> Unit) {
    var start = 0
    chords.withIndex().sortedBy { it.value.position }.forEach { (index, chord) ->
        val position = chord.position.coerceIn(start, text.length)
        onWords(start, position)
        onChord(index, if (chord.isMark) chord.name else "[${chord.name}]")
        start = if (chord.isMark) minOf(position + chord.name.length, text.length) else position
    }
    onWords(start, text.length)
}

/** What a row may be broken after inside a chord's name: the slash of a `D/F#`, the minus of a `C-7` (a dash too), the mark of a `C!7`. */
private val BREAKABLE = Regex("[/!?\u2013\u2014-]")

/** Drawn as nothing, and never broken at. */
private const val WORD_JOINER = '\u2060'
