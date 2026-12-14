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

import com.pandulapeter.campfire.chordpro.backing.BackingEdit
import com.pandulapeter.campfire.chordpro.backing.BackingNormalization
import com.pandulapeter.campfire.chordpro.backing.StyleLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner

/**
 * The style a grid section plays, written as a `{x_campfire_style: <name>}` line inside its block
 * (`{start_of_grid: Chorus}`, then `{x_campfire_style: Funk}`): a style's name or a built-in's id, as the song's own
 * style line names the song's. Standing among the section's lines, it goes wherever they go (a move, a duplicate, a
 * removal), and no edit of its bars, label, shape, or hiding touches it, since a directive is no line of the grid. A grid
 * without one plays the song's style. Every other ChordPro program passes over an `x_` directive wherever it stands.
 */
internal object GridSectionStyles {

    /** The style [span]'s first style line naming something names, as a writer would write it, or null where none does. */
    fun styleOf(span: GridEnvironmentSpan): String? = span.directives.firstNotNullOfOrNull(StyleLines::nameOn)

    /**
     * [text] with the grid [span] playing [styleName] (written as a writer writes a name), or naming none where that is null or
     * blank: its first style line naming something (else its first) rewritten where it stands and every other one taken
     * out, or a new one written as the first line after its start line; every style line taken out for none.
     */
    fun withSectionStyle(text: String, span: GridEnvironmentSpan, styleName: String?): String =
        withStyle(text, span.directives, insertAt = span.start + span.startLineCount, styleName = styleName)

    /**
     * [text] with the block whose directive lines are [directives] playing [styleName], as [withSectionStyle] writes a
     * grid's: a new style line written at the line [insertAt], the first after the block's start line. A tune's
     * (`{start_of_abc}`) is written so too ([ChordProTunes.withTuneStyle]).
     */
    fun withStyle(text: String, directives: List<ChordProLineScanner.ScannedLine>, insertAt: Int, styleName: String?): String {
        val wanted = styleName?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }
        val lines = directives.filter(StyleLines::isStyleLine)
        val kept = wanted?.let { lines.firstOrNull { StyleLines.nameOn(it) != null } ?: lines.firstOrNull() }
        val edit = BackingEdit()
        lines.filter { it != kept }.forEach { edit.replace(it, newLine = null) }
        when {
            wanted == null -> Unit
            kept == null -> edit.insert(insertAt, listOf(StyleLines.lineOf(wanted)))
            StyleLines.nameOn(kept) != wanted -> edit.replace(kept, kept.raw.takeWhile { it.isWhitespace() } + StyleLines.lineOf(wanted))
        }
        return edit.applyTo(text)
    }
}
