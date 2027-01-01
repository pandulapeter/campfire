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

import com.pandulapeter.campfire.chordpro.model.ChordProLine

/**
 * One change of a lyric line: its words from [start] until [end] replaced by [words] (a line break in them splitting the
 * line there, a bracket being one of the words), holding [chords], each at its place in them. [ChordProLyricWords] makes it, the same
 * way, of the line as drawn and of the line as written.
 *
 * Where a chord of the line stands right where the words go, the edit has to say which side of them it keeps to: the
 * line's first [chordsBefore] chords (marks not counted) stay before them, the others go after. Null where nothing is
 * known of it: a chord whose letters are taken stays before the words, one standing where they are put in goes after.
 */
public data class ChordProLyricEdit(
    val start: Int,
    val end: Int,
    val words: String,
    val chords: List<Chord> = emptyList(),
    val chordsBefore: Int? = null,
) {

    /** The chord [name] standing before the character at [position] of the edit's words, at their end past the last. */
    public data class Chord(val position: Int, val name: String)

    /** Whether the edit leaves the line as it is. */
    public val isEmpty: Boolean get() = start == end && words.isEmpty() && chords.isEmpty()

    /** Where a caret stands that typed this edit, in the line's words once it is made. */
    public val caret: Int get() = start + words.length
}

/**
 * Where typing stands in a lyric line: the caret at [position] after the line's first [chordsBefore] chords, which the
 * words alone do not tell where chords stand at the caret.
 */
public data class ChordProTypingPlace(val position: Int, val chordsBefore: Int)

/** What was typed as one change of a line ([edit]), and where typing then stands ([place]). */
public data class ChordProTypedEdit(val edit: ChordProLyricEdit, val place: ChordProTypingPlace) {

    public companion object {

        /**
         * The one change of the line [lyrics] (its marks, if any, among its words) that [typed] makes, put in over its words from
         * [start] until [end], the typing before it standing at [place]. Typing the bracket that closes a pair around a
         * name makes it the chord [chordOf] reads in it, its letters and the other bracket being words of the line until
         * then: the edit takes them too. Every other bracket is one of the words, as any character typed is.
         *
         * The words typed go after the chords the caret stands after, those just typed and those whose letters were just
         * taken, so that a syllable typed again keeps its chord; a caret put at a chord stands before it.
         */
        public fun of(
            lyrics: ChordProLine.Lyrics,
            start: Int,
            end: Int,
            typed: String,
            place: ChordProTypingPlace?,
            chordOf: (name: String) -> String?,
        ): ChordProTypedEdit {
            var from = start
            var to = end
            val words = StringBuilder()
            val chords = mutableListOf<ChordProLyricEdit.Chord>()
            typed.forEach { character ->
                val name = if (character == ']') {
                    val line = lyrics.text.substring(0, from) + words
                    val opened = line.lastIndexOfAny(charArrayOf('[', ']', '\n'))
                    // A chord typed just now stands between what is before it and what comes after, which are no one name.
                    val isOneName = opened >= 0 && line[opened] == '[' && chords.none { from + it.position > opened }
                    if (isOneName) chordOf(line.substring(opened + 1))?.also {
                        words.setLength((opened - from).coerceAtLeast(0))
                        from = minOf(from, opened)
                    } else null
                } else {
                    null
                }
                if (name == null) words.append(character) else chords += ChordProLyricEdit.Chord(position = words.length, name = name)
            }
            if (words.endsWith('[')) {
                val closed = lyrics.text.indexOfAny(charArrayOf('[', ']'), startIndex = end)
                if (closed >= 0 && lyrics.text[closed] == ']') chordOf(lyrics.text.substring(end, closed))?.let { name ->
                    words.setLength(words.length - 1)
                    chords += ChordProLyricEdit.Chord(position = words.length, name = name)
                    to = closed + 1
                }
            }
            val passed = lyrics.chords.count { it.position < to }
            val chordsBefore = if (start == to && place?.position == start) {
                place.chordsBefore.coerceIn(passed, lyrics.chords.count { it.position <= to })
            } else {
                passed
            }
            val edit = ChordProLyricEdit(start = from, end = to, words = words.toString(), chords = chords, chordsBefore = chordsBefore)
            return ChordProTypedEdit(edit, ChordProTypingPlace(position = edit.caret, chordsBefore = chordsBefore + chords.size))
        }
    }
}
