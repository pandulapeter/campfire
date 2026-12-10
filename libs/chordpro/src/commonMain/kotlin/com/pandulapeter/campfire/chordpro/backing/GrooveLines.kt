/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.backing

import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.GROOVE

/**
 * The `{x_campfire_groove: <name>}` line, read and written: what names the groove to play, the song's or a section's, by
 * where it stands (the parser's `SectionBuilder.readGroove`). Every such line of a text is a reference to the groove it
 * names wherever it stands, inside a later version's `{start_of_abc}` or `{start_of_tab}` too, so a groove only such a
 * line plays is still played, follows a rename, and goes with a removal. A selector's line
 * (`{x_campfire_groove-guitar: …}`) and a `#` line are no part of the format.
 */
internal object GrooveLines {

    /** The groove [line] names, as a writer writes a name, or null where it is no groove line or names nothing. */
    fun nameOn(line: ChordProLineScanner.ScannedLine): String? = line.takeIf(::isGrooveLine)?.directive?.value
        ?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }

    /** Whether [line] is a groove line, one naming nothing included. */
    fun isGrooveLine(line: ChordProLineScanner.ScannedLine) = !line.isSourceComment && line.directive?.name == GROOVE

    /** The line naming [name], already written as a writer writes a name. */
    fun lineOf(name: String) = "{$GROOVE: $name}"

    /** Every groove a groove line of [text] names, each once, in the order the text first names them. */
    fun referencesIn(text: String): Set<String> = ChordProLineScanner.read(text).mapNotNull(::nameOn).toCollection(linkedSetOf())

    /**
     * [text] with every groove line naming [from] (as a writer writes a name) naming [to] instead, its value rewritten
     * where it stands, or taken out where [to] is null or blank; every other line kept as written.
     */
    fun withRenamed(text: String, from: String, to: String?): String {
        val normalized = BackingNormalization.name(from)
        val typed = to?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }
        val edit = BackingEdit()
        ChordProLineScanner.read(text).forEach { line ->
            if (nameOn(line) != normalized) return@forEach
            edit.replace(line, typed?.let { renamed(line, it) })
        }
        return edit.applyTo(text)
    }

    /** [line] naming [name], every byte around its value kept, or written anew where it is written over several lines. */
    private fun renamed(line: ChordProLineScanner.ScannedLine, name: String): String {
        val value = line.directive?.value?.trim().orEmpty()
        val valueStart = ChordProDirectives.directiveValueStart(line.trimmed)
        if (line.writtenLines.size != 1 || valueStart == null) return line.raw.takeWhile { it.isWhitespace() } + lineOf(name)
        val offset = line.raw.indexOfFirst { !it.isWhitespace() } + valueStart + line.trimmed.substring(valueStart).indexOfFirst { !it.isWhitespace() }
        return line.raw.replaceRange(offset, offset + value.length, name)
    }
}
