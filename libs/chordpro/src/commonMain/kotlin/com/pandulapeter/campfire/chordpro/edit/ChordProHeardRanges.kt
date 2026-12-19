/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.backing.BackingNormalization
import com.pandulapeter.campfire.chordpro.backing.BackingStyleLines
import com.pandulapeter.campfire.chordpro.backing.BackingTrackLayout
import com.pandulapeter.campfire.chordpro.grid.GridEnvironmentSpan
import com.pandulapeter.campfire.chordpro.grid.GridTextLine
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.BACKING_FILL
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.BACKING_TRACK
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.STYLE_END
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.STYLE_START

/**
 * Where a text writes what a backing plays, for an editor to light what is heard behind its letters, every range one of
 * the whole text: each written bar of each grid ([barRange]) and each step of each track of each of its styles
 * ([tracksOf]), since every part of a song may play a style of its own.
 *
 * The bars are found as the grid writer finds them (`GridEnvironmentSpan`, `GridLineText`), so a bar is keyed as the
 * playback names the bar it plays (`GridPlayedBar.line` and `bar`, the grid's `ChordProLine.Grid.environment`); the
 * steps as the backing reader and the problems read them (`BackingTrackLayout`), each track numbered as the player
 * numbers the style's tracks. A line continued with a backslash over several written lines keeps its place among the
 * others but has no range, since its joined text stands nowhere in the text. Both are read in one walk each, linear in
 * the text, so a caller may work this out once per version of a text (off the main thread, as it reads the whole text).
 */
public class ChordProHeardRanges private constructor(
    private val bars: List<List<List<IntRange>>>,
    private val tracksByStyle: Map<String, List<List<List<IntRange>>>>,
) {

    /**
     * The steps of each track of the first style of the text named [styleName] (compared as the backing reader compares
     * names), in the player's order: per pattern bar, the range of each step token. A strum track, and a track written
     * over several lines, has no bars; a style the text does not write has no tracks.
     */
    public fun tracksOf(styleName: String): List<List<List<IntRange>>> = tracksByStyle[BackingNormalization.name(styleName)].orEmpty()

    /**
     * Where the bar [bar] of the line [line] of the grid environment [environment] is written: from after its opening
     * bar line to before its closing one, or from its first cell or to its last where a side writes none. Null where the
     * text writes no such bar.
     */
    public fun barRange(environment: Int, line: Int, bar: Int): IntRange? = bars.getOrNull(environment)?.getOrNull(line)?.getOrNull(bar)

    public companion object {

        /** The ranges of [text]. */
        public fun of(text: String): ChordProHeardRanges {
            val lineStarts = ChordProLines.lineStartOffsets(text)
            val bars = GridEnvironmentSpan.spansOf(text).map { span -> span.lines.map { barRangesOf(it, lineStarts) } }
            return ChordProHeardRanges(bars = bars, tracksByStyle = trackRangesOf(text, lineStarts))
        }

        private fun barRangesOf(line: GridTextLine, lineStarts: IntArray): List<IntRange> {
            if (line.writtenLineCount != 1) return emptyList()
            val lineText = line.text
            // The writer reads a bar's tokens as the words they were cut from; a margin read otherwise places nothing.
            if (lineText.tokens.size != lineText.words.size) return emptyList()
            val lineStart = lineStarts[line.index]
            return lineText.bars.map { span ->
                val start = span.opening?.let { lineText.words[it].range.last + 1 } ?: lineText.words[span.cells.first].range.first
                val end = span.closing?.let { lineText.words[it].range.first } ?: (lineText.words[span.cells.last].range.last + 1)
                lineStart + start until lineStart + end
            }
        }

        /**
         * The steps of the tracks of each style of [text] by its normalized name, the first of each name, walked as
         * `ChordProBacking` reads styles.
         */
        private fun trackRangesOf(text: String, lineStarts: IntArray): Map<String, List<List<List<IntRange>>>> {
            val styles = mutableMapOf<String, List<List<List<IntRange>>>>()
            var tracks: MutableList<List<List<IntRange>>>? = null
            for (line in ChordProLineScanner.read(text)) {
                val directive = line.directive ?: continue
                when (directive.name) {
                    STYLE_START -> {
                        // A style opened inside another ends it, as the reader ends it.
                        val name = BackingNormalization.name(BackingStyleLines.read(directive.value).name)
                        tracks = if (name in styles) null else mutableListOf<List<List<IntRange>>>().also { styles[name] = it }
                    }
                    STYLE_END -> tracks = null
                    BACKING_TRACK, BACKING_FILL -> tracks?.let { current ->
                        // The player numbers only the lines that read as a track, as the reader drops the rest.
                        if (BackingTrackLayout.of(directive.value.orEmpty()) != null) current += stepRangesOf(line, lineStarts)
                    }
                }
            }
            return styles
        }

        private fun stepRangesOf(line: ChordProLineScanner.ScannedLine, lineStarts: IntArray): List<List<IntRange>> {
            if (line.writtenLines.size != 1) return emptyList()
            val raw = line.raw
            val indent = raw.indexOfFirst { !it.isWhitespace() }
            val close = raw.lastIndexOf('}')
            val valueStart = ChordProDirectives.directiveValueStart(line.trimmed)?.plus(indent)?.takeIf { it <= close } ?: return emptyList()
            val layout = BackingTrackLayout.of(raw.substring(valueStart, close)) ?: return emptyList()
            val offset = lineStarts[line.index] + valueStart
            return layout.bars.map { bar -> bar.map { step -> offset + step.range.first..offset + step.range.last } }
        }
    }
}
