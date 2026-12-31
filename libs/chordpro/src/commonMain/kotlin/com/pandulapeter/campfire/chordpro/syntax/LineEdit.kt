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

/** The characters of a line at [range] written as [text] instead, every other one of it staying. */
internal class LineEdit(val range: IntRange, val text: String) {

    /** This without the characters it leaves as they are at either end, or null where it changes none. */
    fun trimmedOn(line: String): LineEdit? {
        val old = line.substring(range)
        val kept = old.commonPrefixWith(text).length
        val keptAtEnd = old.drop(kept).commonSuffixWith(text.drop(kept)).length
        if (kept + keptAtEnd == old.length && old.length == text.length) return null
        return LineEdit(range.first + kept..range.last - keptAtEnd, text.substring(kept, text.length - keptAtEnd))
    }
}

/** This line with [edits], in the order they stand in it, made. */
internal fun String.withEdits(edits: List<LineEdit>): String = if (edits.isEmpty()) this else buildString {
    var consumedUntil = 0
    edits.forEach { edit ->
        append(this@withEdits, consumedUntil, edit.range.first)
        append(edit.text)
        consumedUntil = edit.range.last + 1
    }
    append(this@withEdits, consumedUntil, this@withEdits.length)
}
