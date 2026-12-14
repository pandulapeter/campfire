/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import com.pandulapeter.campfire.chordpro.syntax.ChordProLineOffsets

/**
 * The line of the field's [field] text that is the line [line] of the Visual pane's [draft] of it. The draft holds a copy
 * of each built-in style the song names by its id, written into the song's header (`SongBackingText.openedTextOf`),
 * where the field holds the id alone, and its chords in the file's notation, which moves no line; so every line after
 * the header, every part's line, is the same line counted from the end.
 */
internal fun fieldLineOf(draft: CharSequence, field: CharSequence, line: Int) = (line - (lineCountOf(draft) - lineCountOf(field))).coerceAtLeast(0)

/**
 * How many lines [text] has, every line break ending one as [ChordProLineOffsets] counts them, and one more after the last
 * break even where nothing follows it: [fieldLineOf] subtracts two counts, which only needs both made one way.
 */
private fun lineCountOf(text: CharSequence): Int {
    var count = 1
    var offset = ChordProLineOffsets.lineEndOf(text, 0)
    while (offset < text.length) {
        count++
        offset = ChordProLineOffsets.lineEndOf(text, offset + ChordProLineOffsets.lineBreakLengthAt(text, offset))
    }
    return count
}
