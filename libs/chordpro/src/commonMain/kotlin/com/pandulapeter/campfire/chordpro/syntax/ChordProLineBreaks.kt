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
 * A song's text with plain `\n` line breaks for an editor, and back with the ones its file is written with. Only a file
 * that ends every line alike is converted: one that mixes its line breaks could not be put back as it was, so its text is
 * the same on both sides.
 */
public object ChordProLineBreaks {

    /** [fileText] with every line break a `\n`, or as it is where it mixes them. */
    public fun plain(fileText: String): String = when (lineBreakOf(fileText)) {
        CRLF -> fileText.replace(CRLF, LF)
        CR -> fileText.replace(CR, LF)
        else -> fileText
    }

    /** [text] with every line break written as [fileText] writes its own, or as it is where that mixes them or has none. */
    public fun asWrittenIn(fileText: String, text: String): String {
        val lineBreak = lineBreakOf(fileText) ?: return text
        val plain = if (CR in text) text.replace(CRLF, LF).replace(CR, LF) else text
        return if (lineBreak == LF) plain else plain.replace(LF, lineBreak)
    }

    /** The one line break [text] ends all its lines with, or null for a text that mixes them or has none. */
    private fun lineBreakOf(text: String): String? {
        var found: String? = null
        var offset = ChordProLineOffsets.lineEndOf(text, 0)
        while (offset < text.length) {
            val next = offset + ChordProLineOffsets.lineBreakLengthAt(text, offset)
            val lineBreak = if (next - offset == 2) CRLF else if (text[offset] == '\r') CR else LF
            if (found != null && found != lineBreak) return null
            found = lineBreak
            offset = ChordProLineOffsets.lineEndOf(text, next)
        }
        return found
    }

    private const val LF = "\n"
    private const val CR = "\r"
    private const val CRLF = "\r\n"
}
