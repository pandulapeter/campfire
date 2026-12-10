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

/**
 * Written lines as character offsets, every line break (`\r\n`, `\n`, a lone `\r`) ending one, as the song's lines are
 * counted ([ChordProLineScanner], [ChordProLines.splitLines]): a CR-only file, an old Mac export, is kept byte for byte
 * through edits, so an editor counting `\n` alone would put an offset on the wrong line of one, and between a CRLF's two
 * characters of every file written on Windows.
 */
public object ChordProLineOffsets {

    /** The offset the written line [line] of [text] starts at; the text's end where it has fewer lines. */
    public fun lineStartOf(text: CharSequence, line: Int): Int {
        var offset = 0
        repeat(line) {
            val end = lineEndOf(text, offset)
            if (end >= text.length) return text.length
            offset = end + lineBreakLengthAt(text, end)
        }
        return offset
    }

    /** The offset of the line break that ends the line starting at [start] in [text], or the text's end for its last line. */
    public fun lineEndOf(text: CharSequence, start: Int): Int {
        var offset = start
        while (offset < text.length && lineBreakLengthAt(text, offset) == 0) offset++
        return offset
    }

    /** How many characters the line break at [offset] of [text] takes: two for `\r\n`, one for `\n` or a lone `\r`, else none. */
    public fun lineBreakLengthAt(text: CharSequence, offset: Int): Int = when (text.getOrNull(offset)) {
        '\r' -> if (text.getOrNull(offset + 1) == '\n') 2 else 1
        '\n' -> 1
        else -> 0
    }
}
