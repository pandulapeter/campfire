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
import com.pandulapeter.campfire.chordpro.backing.GrooveLines

/**
 * The groove a grid section plays, written as a `{x_campfire_groove: <name>}` line inside its block
 * (`{start_of_grid: Chorus}`, then `{x_campfire_groove: Funk}`): a style's name or a built-in's id, as the song's own
 * groove line names the song's. Standing among the section's lines, it goes wherever they go (a move, a duplicate, a
 * removal), and no edit of its bars, label, shape, or hiding touches it, since a directive is no line of the grid. A grid
 * without one plays the song's groove. Every other ChordPro program passes over an `x_` directive wherever it stands.
 */
internal object GridSectionGrooves {

    /** The groove [span]'s first groove line naming something names, as a writer would write it, or null where none does. */
    fun grooveOf(span: GridEnvironmentSpan): String? = span.directives.firstNotNullOfOrNull(GrooveLines::nameOn)

    /**
     * [text] with the grid [span] playing [groove] (written as a writer writes a name), or naming none where that is null or
     * blank: its first groove line naming something (else its first) rewritten where it stands and every other one taken
     * out, or a new one written as the first line after its start line; every groove line taken out for none.
     */
    fun withGroove(text: String, span: GridEnvironmentSpan, groove: String?): String {
        val wanted = groove?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }
        val lines = span.directives.filter(GrooveLines::isGrooveLine)
        val kept = wanted?.let { lines.firstOrNull { GrooveLines.nameOn(it) != null } ?: lines.firstOrNull() }
        val edit = BackingEdit()
        lines.filter { it != kept }.forEach { edit.replace(it, newLine = null) }
        when {
            wanted == null -> Unit
            kept == null -> edit.insert(span.start + span.startLineCount, listOf(GrooveLines.lineOf(wanted)))
            GrooveLines.nameOn(kept) != wanted -> edit.replace(kept, kept.raw.takeWhile { it.isWhitespace() } + GrooveLines.lineOf(wanted))
        }
        return edit.applyTo(text)
    }
}
