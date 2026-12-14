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

import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.syntax.ChordProColors
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * The `{textcolour}` and `{chordcolour}` in force at each written line of a song's [scanned] lines, as the parser keeps
 * them: each holds from where it stands, across sections, until another one changes it. Read once for every block, so
 * that a block's lines ([SongBlockLine.lyrics]) are drawn in the colours the song gives them without the song being read
 * again for each. Only a directive with no selector counts, which every reader reads alike.
 */
internal class ColorsInForce(scanned: List<ChordProLineScanner.ScannedLine>) {
    private val textLines = mutableListOf<Int>()
    private val textColors = mutableListOf<Int?>()
    private val chordLines = mutableListOf<Int>()
    private val chordColors = mutableListOf<Int?>()

    init {
        scanned.forEach { line ->
            if (line.isSourceComment || line.isDelegated) return@forEach
            val directive = line.directive ?: return@forEach
            when (directive.name) {
                ChordProVocabulary.TEXT_COLOUR -> {
                    textLines += line.index
                    textColors += ChordProColors.parse(directive.value)
                }
                ChordProVocabulary.CHORD_COLOUR -> {
                    chordLines += line.index
                    chordColors += ChordProColors.parse(directive.value)
                }
            }
        }
    }

    /** [lyrics], read on the written line [line], in the colours in force there; as it is where none is. */
    fun colored(lyrics: ChordProLine.Lyrics, line: Int): ChordProLine.Lyrics {
        val text = colorAt(textLines, textColors, line)
        val chord = colorAt(chordLines, chordColors, line)
        if (text == null && chord == null) return lyrics
        return lyrics.copy(color = text, chords = if (chord == null) lyrics.chords else lyrics.chords.map { if (it.isAnnotation) it else it.copy(color = chord) })
    }

    /** The colour of the last change among [lines] (in order) before the written line [line], or null where none is. */
    private fun colorAt(lines: List<Int>, colors: List<Int?>, line: Int): Int? {
        val found = lines.binarySearch(line)
        val before = if (found >= 0) found - 1 else -found - 2
        return colors.getOrNull(before)
    }
}
