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

import com.pandulapeter.campfire.chordpro.backing.BackingNormalization
import com.pandulapeter.campfire.chordpro.grid.ChordProPlays
import com.pandulapeter.campfire.chordpro.grid.SungOverDirectives
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.SungOver

/**
 * One section of a song as the file writes it once ([SectionBuilder]): every piece a comment, a break, or a recall cut it
 * into, where in the text it opened, and the `{x_campfire_over}` and `{x_campfire_style}` lines read in it (or heading
 * it). What a text edit of a section's directive finds the section by; never part of the model.
 *
 * @param insertAt The written line a directive of its own goes before: the one after its start line (`{start_of_verse}`,
 *   a Campfire 3 heading), or a paragraph's first line, which a directive heads, or the strokes drawn on that.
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

    /** Whether [endLine] is an `{end_of_…}` that ended it, whichever environment that names, never one ending only a tab, a grid, or notation in it. */
    var isEnded: Boolean = false

    /** The first of the strokes drawn on it, notation, which stand right above its [startLine] and go where it goes; that line where there are none. */
    var drawnFrom: Int = startLine

    /**
     * Its first written line, a directive heading it and the strokes drawn on its first line or on all of it included: where
     * something written directly before it goes.
     */
    val firstLine get() = (directiveLines + styleLines + startLine + insertAt + drawnFrom).min()

    /** The first readable directive read in it or heading it, which is the one that counts. */
    var directive: SungOverDirectives.Value? = null
        private set

    /** The index of the line [directive] was read from, or null where it has none. */
    var directiveLine: Int? = null
        private set

    /** The index of every `{x_campfire_over}` line read in it or heading it, in order, the unreadable ones included. */
    val directiveLines = mutableListOf<Int>()

    /**
     * The style its first style line naming something names, as a writer writes a name, or null where none does: what
     * it plays over the grid it is sung over, in place of that grid's. A style line is no directive of [directiveLines],
     * so it never keeps a hidden grid's label from binding the section.
     */
    var styleName: String? = null
        private set

    /** The index of every `{x_campfire_style}` line read in it or heading it, in order, the ones naming nothing included. */
    val styleLines = mutableListOf<Int>()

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

    /** A `{x_campfire_style}` naming [name] (as written, null for none) read at [line], in it or heading it. */
    fun readStyle(name: String?, line: Int) {
        styleLines += line
        if (styleName == null) styleName = name?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }
    }

    /** Takes over what [heading], the directives read while no section ran, says, which head this one. */
    fun headedBy(heading: SectionGroup) {
        directive = heading.directive
        directiveLine = heading.directiveLine
        directiveLines += heading.directiveLines
        styleName = heading.styleName
        styleLines += heading.styleLines
    }

    companion object {

        /**
         * [blocks] (the parser's top-level ones, before choruses are recalled) with each section of [groups] carrying the
         * grid it is sung over, unless a piece of it holds a grid line of its own: its first readable directive (none where
         * that names [SungOverDirectives.NONE]), else, where it writes no directive at all and holds lyrics, the first hidden grid whose label names it (its label,
         * else its kind's name, [SungOverDirectives.labelKeyOf]). Numbered in the order the file writes them, the
         * directives first, so that a binding by label coming or going renumbers no directive; every piece of a section
         * shares its number.
         */
        fun applied(blocks: List<ChordProBlock>, groups: List<SectionGroup>): List<ChordProBlock> {
            val hiddenLabels = hiddenGridLabelsOf(blocks)
            if (groups.none { it.directive?.isNone == false } && hiddenLabels.isEmpty()) return blocks
            val result = blocks.toMutableList()
            var ordinal = 0
            fun sing(group: SectionGroup, sungOver: (ordinal: Int) -> SungOver) {
                val pieces = group.blocks.map { result[it] as ChordProBlock.Section }
                if (pieces.isEmpty() || pieces.any { piece -> piece.lines.any { it is ChordProLine.Grid } }) return
                val applied = sungOver(ordinal++)
                group.sungOver = applied
                group.blocks.forEach { index -> result[index] = (result[index] as ChordProBlock.Section).copy(sungOver = applied) }
            }
            groups.forEach { group ->
                val directive = group.directive?.takeUnless { it.isNone } ?: return@forEach
                sing(group) { SungOver(name = directive.name, styleName = group.styleName, ordinal = it, times = directive.times) }
            }
            if (hiddenLabels.isEmpty()) return result
            // The first label of each key, as the label a section binds by is the first hidden grid's that matches it.
            val hiddenByKey = buildMap {
                hiddenLabels.forEach { label -> SungOverDirectives.labelKeyOf(label).takeIf { it.isNotEmpty() }?.let { if (it !in this) put(it, label) } }
            }
            groups.forEach { group ->
                if (group.directiveLines.isNotEmpty()) return@forEach
                val first = group.blocks.firstOrNull()?.let { result[it] as ChordProBlock.Section } ?: return@forEach
                if (group.blocks.none { index -> (result[index] as ChordProBlock.Section).lines.any { it is ChordProLine.Lyrics } }) return@forEach
                val name = first.label ?: ChordProPlays.kindNameOf(first.type) ?: return@forEach
                val label = hiddenByKey[SungOverDirectives.labelKeyOf(name)] ?: return@forEach
                sing(group) { SungOver(name = label, styleName = group.styleName, ordinal = it, isImplicit = true) }
            }
            return result
        }

        /** The label of every hidden grid of [blocks] that has one, in the order the file writes them. */
        private fun hiddenGridLabelsOf(blocks: List<ChordProBlock>) = blocks.asSequence()
            .filterIsInstance<ChordProBlock.Section>()
            .flatMap { it.lines.asSequence() }
            .filterIsInstance<ChordProLine.Grid>()
            .filter { it.isHidden }
            .mapNotNull { grid -> grid.label?.takeUnless(SungOverDirectives::isReserved) }
            .distinct()
            .toList()
    }
}
