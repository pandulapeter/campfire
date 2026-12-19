/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.pageSong

/**
 * The lines of a pasted or imported [text]: parted at `\r\n`, `\r`, and `\n`, and at the soft line breaks a word
 * processor or a page puts on the clipboard for a line break within a paragraph (`\u000B`, `\u0085`, `\u2028`,
 * `\u2029`), which a display shows as line breaks and which would otherwise run a chord row into the lyric under it.
 * The one splitting both the page model's lines and the chord sheet converter's, so that a crop's line numbers are the
 * converter's lines. A text ending in a line break ends in an empty line, as `lines()` has it.
 */
public fun textLinesOf(text: String): List<String> {
    val lines = mutableListOf<String>()
    var start = 0
    var index = 0
    while (index < text.length) {
        val character = text[index]
        if (character == '\n' || character == '\r' || character in SOFT_LINE_BREAKS) {
            lines += text.substring(start, index)
            index += if (character == '\r' && text.getOrNull(index + 1) == '\n') 2 else 1
            start = index
        } else {
            index++
        }
    }
    lines += text.substring(start)
    return lines
}

private const val SOFT_LINE_BREAKS = "\u000B\u0085\u2028\u2029"
