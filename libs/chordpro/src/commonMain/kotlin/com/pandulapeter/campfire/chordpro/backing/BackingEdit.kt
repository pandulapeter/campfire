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

import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines

/**
 * The lines [ChordProBacking] rewrites, drops, and adds in a text, applied at once so that every index stays the one the
 * text was read with. A line written over several is replaced whole; every other line is kept as written.
 */
internal class BackingEdit {

    /** By the index of a line's first written line: how many it is written over, and the lines replacing them. */
    private val replacements = mutableMapOf<Int, Pair<Int, List<String>>>()
    private val insertions = mutableMapOf<Int, MutableList<String>>()

    fun replace(line: ChordProLineScanner.ScannedLine, newLine: String?) = replace(line, listOfNotNull(newLine))

    /** Puts [newLines] in place of [line], written lines of another line moved here among them. */
    fun replace(line: ChordProLineScanner.ScannedLine, newLines: List<String>) {
        replacements[line.index] = line.writtenLines.size to newLines
    }

    /** Adds [lines] before the written line at [index], after anything replacing the line above it. */
    fun insert(index: Int, lines: List<String>) {
        if (lines.isNotEmpty()) insertions.getOrPut(index) { mutableListOf() } += lines
    }

    fun applyTo(text: String): String {
        if (replacements.isEmpty() && insertions.isEmpty()) return text
        val lines = ChordProLines.splitLines(text)
        val output = mutableListOf<String>()
        var index = 0
        while (true) {
            insertions[index]?.let(output::addAll)
            if (index >= lines.size) break
            val replacement = replacements[index]
            if (replacement == null) {
                output += lines[index++]
            } else {
                output += replacement.second
                index += replacement.first
            }
        }
        return ChordProLines.joinLines(output, text)
    }
}
