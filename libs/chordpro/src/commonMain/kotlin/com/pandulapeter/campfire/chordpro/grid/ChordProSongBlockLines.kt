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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.MARK

/**
 * The lyric lines of a [SongBlock], each where the text writes it: a line that is no directive, `#` line, or line of a
 * tab, a grid, or an environment handed to another program, read as the parser reads lyrics. A blank line between two of
 * them is kept, so a section drawn of them keeps its stanzas apart; one before the first or after the last is not.
 */
internal object ChordProSongBlockLines {

    /**
     * The lines of a block among [scanned] (in order of their lines) from the one at [from] until the written line
     * [lastLine], each in the [colors] in force where it stands.
     */
    fun linesOf(scanned: List<ChordProLineScanner.ScannedLine>, from: Int, lastLine: Int, colors: ColorsInForce): List<SongBlockLine> {
        val lines = mutableListOf<SongBlockLine>()
        var blank: Int? = null
        var read = 0
        var strokes: IntRange? = null
        for (at in from until scanned.size) {
            val line = scanned[at]
            if (line.index > lastLine) break
            if (line.directive?.name == MARK) strokes = (strokes?.takeIf { it.last + 1 == line.index }?.first ?: line.index)..<line.index + line.writtenLines.size
            if (line.isSourceComment || line.directive != null) continue
            // A text block's prose is read as lyrics, though it is no line of the block's to edit.
            if (line.environment == TEXTBLOCK && line.trimmed.isNotEmpty()) read++
            if (line.isDelegated || isLineMode(line.environment)) continue
            if (line.trimmed.isEmpty()) {
                if (blank == null && lines.isNotEmpty()) blank = line.index
                continue
            }
            blank?.let { lines += SongBlockLine(line = it, lyrics = null) }
            blank = null
            lines += SongBlockLine(
                line = line.index,
                lyrics = colors.colored(ChordProParser.parseLyrics(line.raw), line.index),
                isContinued = line.writtenLines.size > 1,
                lastLine = line.index + line.writtenLines.size - 1,
                lyricIndex = read++,
                firstLine = strokes?.takeIf { it.last + 1 == line.index }?.first ?: line.index,
            )
        }
        return lines
    }

    /** Whether lines in [environment] are a tab's or a grid's, a selector after the name (`tab-guitar`) included. */
    private fun isLineMode(environment: String?) = environment != null && environment.substringBefore('-').let { it == TAB || it == GRID }

    private const val TAB = "tab"
    private const val GRID = "grid"
    private const val TEXTBLOCK = "textblock"
}
