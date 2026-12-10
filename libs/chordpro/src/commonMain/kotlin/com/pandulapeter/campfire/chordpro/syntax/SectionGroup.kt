/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.syntax

import com.pandulapeter.campfire.chordpro.grid.SungOverDirectives
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.SungOver

/**
 * One section of a song as the file writes it once ([SectionBuilder]): every piece a comment, a break, or a recall cut it
 * into, where in the text it opened, and the `{x_campfire_over}` lines read in it (or heading it). What a text edit of a
 * section's directive finds the section by; never part of the model.
 *
 * @param insertAt The written line a directive of its own goes before: the one after its start line (`{start_of_verse}`,
 *   a Campfire 3 heading), or a paragraph's first line, which a directive heads.
 * @param isParagraph Whether nothing but its lines opened it: an unnamed paragraph, which a directive heads.
 * @param startLine The written line that opened it: its start line, its heading, or a paragraph's first line.
 * @param isExplicit Whether a `{start_of_…}` opened it, rather than a paragraph's lines or a Campfire 3 heading.
 */
internal class SectionGroup(val insertAt: Int, val isParagraph: Boolean, val startLine: Int = insertAt, val isExplicit: Boolean = false) {

    /**
     * Its last written line: its `{end_of_…}`, else the last line read in it that is not blank. What a text edit moving,
     * copying, or removing the section takes up to.
     */
    var endLine: Int = startLine

    /** Its first written line, a directive heading it included: where something written directly before it goes. */
    val firstLine get() = (directiveLines + startLine).min()

    /** The first readable directive read in it or heading it, which is the one that counts. */
    var directive: SungOverDirectives.Value? = null
        private set

    /** The index of the line [directive] was read from, or null where it has none. */
    var directiveLine: Int? = null
        private set

    /** The index of every `{x_campfire_over}` line read in it or heading it, in order, the unreadable ones included. */
    val directiveLines = mutableListOf<Int>()

    /** Where its pieces are in the song's top-level blocks, in order. */
    val blocks = mutableListOf<Int>()

    /** What the song's sections are sung over, set by [applied]: null where its directive takes no effect. */
    var sungOver: SungOver? = null
        private set

    fun read(value: SungOverDirectives.Value?, line: Int) {
        directiveLines += line
        if (directive == null && value != null) {
            directive = value
            directiveLine = line
        }
    }

    /** Takes over what [heading], the directives read while no section ran, says, which head this one. */
    fun headedBy(heading: SectionGroup) {
        directive = heading.directive
        directiveLine = heading.directiveLine
        directiveLines += heading.directiveLines
    }

    companion object {

        /**
         * [blocks] (the parser's top-level ones, before choruses are recalled) with each section of [groups] carrying the
         * grid it is sung over: its first readable directive, unless a piece of it holds a grid line of its own; numbered
         * in the order the file writes them, every piece of a section sharing its number.
         */
        fun applied(blocks: List<ChordProBlock>, groups: List<SectionGroup>): List<ChordProBlock> {
            if (groups.none { it.directive != null }) return blocks
            val result = blocks.toMutableList()
            var ordinal = 0
            groups.forEach { group ->
                val directive = group.directive ?: return@forEach
                val pieces = group.blocks.map { result[it] as ChordProBlock.Section }
                if (pieces.any { piece -> piece.lines.any { it is ChordProLine.Grid } }) return@forEach
                val sungOver = SungOver(name = directive.name, groove = directive.groove, ordinal = ordinal++, times = directive.times)
                group.sungOver = sungOver
                group.blocks.forEach { index -> result[index] = (result[index] as ChordProBlock.Section).copy(sungOver = sungOver) }
            }
            return result
        }
    }
}
