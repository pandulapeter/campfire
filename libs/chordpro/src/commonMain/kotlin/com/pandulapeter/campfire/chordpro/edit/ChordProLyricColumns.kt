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

import com.pandulapeter.campfire.chordpro.syntax.ChordProMarkup
import com.pandulapeter.campfire.chordpro.syntax.MarkupSymbols

/**
 * A lyric cut into the pieces a chord may stand before, each with the columns the editor's monospace field draws it in:
 * a markup tag or a character reference is drawn raw, a column per character; an emoji (a surrogate pair) takes about
 * two cells of a colour emoji font; a combining mark is drawn on its letter with no advance; a tab is drawn as one space.
 * Only a piece's start is a place to insert a chord, so none is ever split.
 */
internal object ChordProLyricColumns {

    internal enum class Kind { TEXT, SPACE, OPENING_TAG, OTHER_TAG }

    /** The UTF-16 range [start] until [end] of a lyric, drawn from [column] over [width] columns. */
    internal class Atom(val start: Int, val end: Int, val column: Int, val width: Int, val kind: Kind) {
        val isTag get() = kind == Kind.OPENING_TAG || kind == Kind.OTHER_TAG
    }

    fun atoms(lyric: String): List<Atom> {
        val atoms = mutableListOf<Atom>()
        var index = 0
        var column = 0
        fun add(end: Int, width: Int, kind: Kind) {
            atoms += Atom(start = index, end = end, column = column, width = width, kind = kind)
            column += width
            index = end
        }
        while (index < lyric.length) {
            val character = lyric[index]
            val tag = if (character == '<') ChordProMarkup.tagAt(lyric, index) else null
            val entity = if (character == '&') MarkupSymbols.entityAt(lyric, index) else null
            when {
                tag != null -> add(
                    end = index + tag.length,
                    width = tag.length,
                    kind = if (!tag.isClosing && !tag.isSelfClosing) Kind.OPENING_TAG else Kind.OTHER_TAG,
                )
                entity != null -> add(end = index + entity.second, width = entity.second, kind = Kind.TEXT)
                character.isHighSurrogate() && lyric.getOrNull(index + 1)?.isLowSurrogate() == true -> add(end = index + 2, width = 2, kind = Kind.TEXT)
                character.isWhitespace() -> add(end = index + 1, width = 1, kind = Kind.SPACE)
                else -> {
                    var end = index + 1
                    while (end < lyric.length && lyric[end].isMark()) end++
                    add(end = end, width = 1, kind = Kind.TEXT)
                }
            }
        }
        return atoms
    }

    /**
     * Where in the lyric of [atoms] a chord whose bracket stands at [bracketColumn] goes: before the word whose first
     * letter the bracket stands over, else before the piece its name starts over, in either case before the opening tags
     * directly before it, so it stands outside the formatting that opens the word. Null past the lyric's last column.
     */
    fun chordIndex(atoms: List<Atom>, bracketColumn: Int): Int? {
        val wordStart = atoms.indexOfFirst { it.column == bracketColumn && it.kind == Kind.TEXT }
            .takeIf { it >= 0 && atoms.subList(0, it).lastOrNull { atom -> !atom.isTag }?.kind != Kind.TEXT }
        var chosen = wordStart ?: atoms.indexOfFirst { bracketColumn + 1 in it.column until it.column + it.width }.takeIf { it >= 0 } ?: return null
        while (chosen > 0 && atoms[chosen - 1].kind == Kind.OPENING_TAG) chosen--
        return atoms[chosen].start
    }

    private fun Char.isMark() = category == CharCategory.NON_SPACING_MARK || category == CharCategory.ENCLOSING_MARK
}
