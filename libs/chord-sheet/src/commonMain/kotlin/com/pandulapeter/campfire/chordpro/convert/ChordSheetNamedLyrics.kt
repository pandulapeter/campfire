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

/**
 * Which headings of lyrics with no chord among them are headings: over chords a line of a heading's word names what follows,
 * but over words alone it may be their first line (`Solo` over a Spanish verse). The paste as a whole tells: once one of its
 * headings is sure, every heading's word that opens a stanza is a heading too, whatever part it names, and with none sure
 * each is a lyric.
 */
internal object ChordSheetNamedLyrics {

    private const val MARKS = ":[](){}"

    /**
     * [kinds] of [lines] by that. A heading is sure where it is written as one (a colon, brackets, a number) or stands apart
     * from the words over and under it, and so are two that name a sung part: right under words it may be the last of them.
     * One in brackets has the paste converted whatever else it holds, and then what was read as a heading within a stanza is
     * one too, as it is over chords.
     */
    fun kindsOf(lines: List<Rendered>, kinds: List<LineKind>): List<LineKind> {
        val isWritten = { at: Int -> kinds[at] == LineKind.SECTION && (lines[at].text.any { it in MARKS || it.isDigit() } || opensStanza(kinds, at) && isSpace(kinds, at + 1)) }
        val isBracketed = isAnyBracketed(lines, kinds)
        val openings = kinds.indices.filter { opensStanza(kinds, it) && isHeadingWord(lines[it], kinds[it]) }.toSet()
        val isAnySure = kinds.indices.any(isWritten) || openings.count { lines[it].heading?.type != null } > 1
        return kinds.mapIndexed { at, kind ->
            when {
                isWritten(at) || isAnySure && at in openings -> LineKind.SECTION
                kind == LineKind.SECTION && !isBracketed -> LineKind.LYRIC
                else -> kind
            }
        }
    }

    /** Whether a heading among [lines] is in brackets (`[Verse]`), which ChordPro would read as a chord. */
    fun isAnyBracketed(lines: List<Rendered>, kinds: List<LineKind>) = kinds.indices.any { kinds[it] == LineKind.SECTION && lines[it].text.trimStart().startsWith('[') }

    /**
     * Whether a heading among [lines] names a verse, a chorus, or a bridge with words under it: one only played is written as a
     * comment, which leaves lyrics as they are, and a heading's word pasted by itself is a word.
     */
    fun isAnyPartNamed(lines: List<Rendered>, kinds: List<LineKind>) = kinds.indices.any { at ->
        kinds[at] == LineKind.SECTION && opensStanza(kinds, at) && lines[at].heading?.type != null &&
            (at + 1 until kinds.size).firstOrNull { kinds[it] != LineKind.BLANK }?.let { kinds[it] == LineKind.LYRIC } == true
    }

    /** Whether [line] is a heading's words, one read as a lyric for being as likely sung (`Hook`, `Final chorus`) included. */
    private fun isHeadingWord(line: Rendered, kind: LineKind) = kind == LineKind.SECTION || kind == LineKind.LYRIC && line.heading != null

    private fun opensStanza(kinds: List<LineKind>, at: Int) = isSpace(kinds, at - 1)

    private fun isSpace(kinds: List<LineKind>, at: Int) = kinds.getOrElse(at) { LineKind.BLANK } == LineKind.BLANK
}
