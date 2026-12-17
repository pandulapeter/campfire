/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

/**
 * How many times a section plays, as its grid's own repeat signs say: `|:` on its first bar and `:|` on its last, with a
 * count past two after them (`:| x3`), or a count after a grid of one line and no signs. A grid writing any other repeat
 * (one inside it, a volta, a count on another line) says it in its bars, which a number of passes cannot, and one
 * with other text after its last bar (`| G | x2 fast`, which plays no count) has no place for a count; either is left
 * as written.
 */
internal object GridSectionPasses {

    private const val REPEAT_START = "|:"
    private const val REPEAT_END = ":|"
    private const val BAR_LINE = "|"

    /** The passes [written] (a grid's lines) plays its bars, or null where its repeats are its own (see the object). */
    fun passesOf(written: List<GridWrittenLine>): Int? {
        val chordLines = written.filter { !it.isStrumRow && it.bars.isNotEmpty() }
        if (chordLines.isEmpty()) return null
        val bars = chordLines.flatMap { it.bars }
        if (bars.any { it.volta != null }) return null
        val counts = chordLines.map { line -> line.trailing?.let(ChordProGridPlayback::countOf) }
        if (counts.dropLast(1).any { it != null }) return null
        val trailing = chordLines.last().trailing?.trim()?.takeIf { it.isNotEmpty() }
        if (trailing != null && counts.last() == null) return null
        val first = bars.first().opening
        val last = bars.last().closing
        val hasInnerRepeat = bars.withIndex().any { (index, bar) ->
            (index > 0 && (bar.opening.opensRepeat || bar.opening.closesRepeat)) || (index < bars.lastIndex && (bar.closing.opensRepeat || bar.closing.closesRepeat))
        }
        if (hasInnerRepeat) return null
        val count = counts.last()
        return when {
            first == GridBarLineKind.REPEAT_START && last == GridBarLineKind.REPEAT_END -> count ?: 2
            first.opensRepeat || first.closesRepeat || last.opensRepeat || last.closesRepeat -> null
            count != null -> if (chordLines.size == 1) count else null
            else -> 1
        }
    }

    /**
     * [text] with the grid [environment] played [passes] times: its first bar opened by `|:` and its last closed by `:|`
     * for two passes or more, a count after it for three or more, and plain bar lines with no count for one. Unchanged
     * where the grid's repeats are its own ([passesOf]) or it plays that many already; every other character is kept.
     * Repeat signs replace the section's outer bar lines, so a final (`|.`) or double (`||`) one given a repeat is a plain
     * bar line once the repeat is taken off.
     */
    fun withPasses(text: String, environment: Int, passes: Int): String {
        val edit = GridEdit(text, environment)
        val current = passesOf(edit.written) ?: return text
        if (passes < 1 || current == passes) return text
        val chordLines = edit.written.indices.filter(edit::isChordLine)
        val firstLine = chordLines.first()
        val lastLine = chordLines.last()
        val isRepeated = passes > 1
        val lastText = edit.textOf(lastLine) ?: return text
        edit.write(lastLine, lastText.withEnd(closing = if (isRepeated) REPEAT_END else BAR_LINE, count = passes.takeIf { it > 2 }))
        val firstText = edit.textOf(firstLine) ?: return text
        edit.write(firstLine, firstText.withStart(opening = if (isRepeated) REPEAT_START else BAR_LINE))
        return edit.applied()
    }
}
