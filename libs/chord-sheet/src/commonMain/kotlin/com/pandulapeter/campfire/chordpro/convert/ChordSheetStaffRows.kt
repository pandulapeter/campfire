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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.tokens

/**
 * The rows of a song's [lines] printed against a tab staff that are the staff's own, kept in the tab as they stand: written
 * as lyrics or chords they would cut it in two, or lose the columns that say which fret each is for.
 */
internal class ChordSheetStaffRows(
    private val lines: List<Rendered>,
    private val features: List<LineFeatures>,
    private val candidates: List<List<Token>?>,
) {

    private val strings = ChordSheetStaves.tabStrings(lines.map { it.text })

    /**
     * Whether each line is a staff's: its strings ([ChordSheetStaves.tabStrings]), the rows of marks under it, and over it
     * the rows of marks, each touching the next, up to a row of chord names, which names the bars and ends them. A row of
     * chords under a staff is as likely played after it, so it is none of the staff's.
     */
    fun staffLines(): List<Boolean> {
        val isStaff = strings.toBooleanArray()
        for (index in strings.indices) {
            if (!strings[index]) continue
            if (index > 0 && !strings[index - 1]) {
                var at = index - 1
                while (at >= 0 && !isStaff[at] && (isMark(at) || isNames(at) || isPlayer(at, isTouching = at == index - 1))) {
                    isStaff[at] = true
                    at = if (!isMark(at) && isNames(at)) -1 else at - 1
                }
            }
            var under = index + 1
            while (under < lines.size && !isStaff[under] && isMark(under)) isStaff[under++] = true
        }
        return isStaff.toList()
    }

    /** A row of chords, or one with a remark or two among them, set as wide apart (`C    G/B    Am   Let Ring`), as no sung line is. */
    private fun isNames(index: Int): Boolean {
        if (candidates[index] != null) return true
        val words = tokens(lines[index].text).filter { word -> word.text.any(Char::isLetterOrDigit) }
        fun isName(word: Token) = word.text.substringBefore('(').let { it.isNotEmpty() && rowChord(it) }
        val names = words.count(::isName)
        val gaps = words.zipWithNext { one, next -> next.index - one.end }
        return names >= 2 && names * 2 >= words.size && isName(words.first()) && gaps.count { it > 1 } * 2 >= gaps.size
    }

    /**
     * Who plays the staff (`Gtr I`): a few words over it that stand among its rows, under one of marks, or under the chord
     * names and over one of marks. Right between chords and a staff they are as likely sung.
     */
    private fun isPlayer(index: Int, isTouching: Boolean): Boolean {
        val text = lines[index].text.trim()
        return index > 0 && text.isNotEmpty() && !text.startsWith('(') && features[index].heading == null && !features[index].isLabel && !isDetail(index) &&
            text.split(' ').count(String::isNotEmpty) <= MOST_PLAYER_WORDS && (isMark(index - 1) || !isTouching && candidates[index - 1] != null)
    }

    /**
     * A row of playing marks (`PM---|   PM`, `let ring`), one opening with a bar line of the staff's (`|Guitar I`), or one with
     * no word, no two letters standing together (strumming arrows, note lengths `Q E E`, a meter, `H.N. . .`, frets `(1) (2)`).
     * Dashes and bars alone are the wrapped end of each string, a colon names what follows, tells the time, or repeats a
     * line that is sung (`||: The river runs :||`), and a line opening with `#` would be a comment in the file.
     */
    private fun isMark(index: Int): Boolean {
        val text = lines[index].text.trim()
        if (strings[index]) return false
        if (tabMarks.matches(text)) return true
        if (text.none { it !in "-| " } || candidates[index] != null) return false
        if (features[index].heading != null || features[index].isLabel || isDetail(index)) return false
        if (':' in text) return false
        return isBarred(text) || text.first() != '#' && !ChordSheetVerseNumbers.isAlone(text) &&
            text.zipWithNext().none { (one, next) -> one.isLetter() && next.isLetter() }
    }

    /** Whether [text] opens with a bar line and holds words that are not mostly chords, as a grid's row is. */
    private fun isBarred(text: String): Boolean {
        if (!text.startsWith('|')) return false
        val words = tokens(text).filter { word -> word.text.any(Char::isLetterOrDigit) }
        return words.isNotEmpty() && words.count { rowChord(it.text) } * 2 < words.size
    }

    /** Whether the line is one of the song's details (`Tempo: 90`). A meter alone counts the staff under it. */
    private fun isDetail(index: Int) = features[index].metadata != null || features[index].headerRow != null && lines[index].text.any(Char::isLetter)

    private companion object {
        const val MOST_PLAYER_WORDS = 3
        val tabMarks = Regex("^[-|.~* ]*(?:(?:P\\.?M\\.?|N\\.?H\\.?|A\\.?H\\.?|let ring|harm\\.?)[-|.~* ]*)+$", RegexOption.IGNORE_CASE)
    }
}
