/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricWords
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockChanges
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent.Change
import com.pandulapeter.campfire.chordpro.model.ChordProLine.Lyrics.Formatting
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.formattingToggle

/** What a line's More menu (or its keys) sets on the Visual pane: Bold, Italic, or Underline, or a text or chord colour. */
@Immutable
internal sealed interface LineFormat {

    /** The [style] toggled over the words selected, else the whole line's, as the quick buttons' button toggles it. */
    data class Styled(val style: Formatting.Style) : LineFormat

    /** The line in [color] (a ChordPro colour name) of [setting], a text or a chord colour, as the quick buttons' menus write it. */
    data class Colored(val setting: Change.Setting, val color: String) : LineFormat
}

/**
 * [text] with [format] set on its lyric line [line] (written over several lines, written on one first): a style over its
 * words from [start] until [end], the whole line's where they are the same (the quick buttons' toggle, `formattingToggle`, over
 * the stretch they are written on, [ChordProLyricWords.writtenRangeOf]), or a colour around it. The index of the line
 * where it now stands, beside the text; null where nothing could be written (a line of no words takes no style).
 */
internal fun withLineFormatted(text: String, line: Int, format: LineFormat, start: Int, end: Int): Pair<String, Int>? {
    val unbroken = ChordProLyricWords.withLineUnbroken(text, line)
    return when (format) {
        is LineFormat.Styled -> {
            val words = if (start == end) 0..<Int.MAX_VALUE else minOf(start, end)..<maxOf(start, end)
            val range = ChordProLyricWords.writtenRangeOf(unbroken, line, words.first, words.last + 1) ?: return null
            val toggle = formattingToggle(unbroken, range.first, range.last + 1, format.style)
            unbroken.replaceRange(toggle.start, toggle.end, toggle.text) to line
        }
        is LineFormat.Colored -> ChordProBlockChanges.withLinesColored(unbroken, line..line, format.setting, format.color)?.let { edit ->
            edit.text to (edit.lines.firstOrNull() ?: line)
        }
    }
}
