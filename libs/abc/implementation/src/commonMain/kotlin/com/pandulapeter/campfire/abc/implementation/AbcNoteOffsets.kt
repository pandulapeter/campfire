/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.abc.implementation

import com.pandulapeter.campfire.abc.api.AbcSystem
import com.pandulapeter.campfire.chordpro.text.replaceInOnePass

/**
 * Moves the note boxes of a rendering ([AbcSystem.NOTE_CLASS]) from where abc2svg read each note, in [source] (the
 * [headerLength] characters of the header, then the tune as rewritten for it), to where [tune] writes it. The rewrites
 * keep every line where it is and change only lines of their own, so a note is found by its line and its column; one
 * whose column the line of [tune] does not reach (a rewritten line) loses its offset.
 */
internal class AbcNoteOffsets(private val source: String, private val headerLength: Int, tune: String) {

    private val sourceLineStarts = lineStartsOf(source, from = headerLength)
    private val tuneLineStarts = lineStartsOf(tune, from = 0)
    private val tuneLength = tune.length

    /** [svg] with each note box's offset moved into the tune, or taken off where it cannot be. */
    fun inTune(svg: String): String = NOTE_START.replaceInOnePass(svg) { match ->
        val offset = match.groupValues[1].toIntOrNull()?.let(::tuneOffsetOf)
        if (offset == null) "" else "${AbcSystem.NOTE_START_ATTRIBUTE}=\"$offset\""
    }

    /** Where [sourceOffset] is in the tune, or null for one in the header or past the line it stands for. */
    internal fun tuneOffsetOf(sourceOffset: Int): Int? {
        if (sourceOffset < headerLength || sourceOffset >= source.length) return null
        val line = sourceLineStarts.binarySearch(sourceOffset).let { if (it >= 0) it else -it - 2 }
        val column = sourceOffset - sourceLineStarts[line]
        val lineStart = tuneLineStarts.getOrNull(line) ?: return null
        val lineEnd = tuneLineStarts.getOrNull(line + 1)?.minus(1) ?: tuneLength
        return (lineStart + column).takeIf { it < lineEnd }
    }

    private companion object {
        val NOTE_START = Regex("""${AbcSystem.NOTE_START_ATTRIBUTE}="(\d+)"""")

        fun lineStartsOf(text: String, from: Int): List<Int> = buildList {
            add(from)
            for (index in from until text.length) if (text[index] == '\n') add(index + 1)
        }
    }
}
