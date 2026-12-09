/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.grid.ChordProSungBars
import com.pandulapeter.campfire.chordpro.grid.SongPlay
import com.pandulapeter.campfire.chordpro.grid.SungBarPosition
import com.pandulapeter.campfire.chordpro.grid.SungBars
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProSong

/**
 * What is heard in a lyric section sung over a grid: the section's directive's ordinal [sung], which of its plays it is
 * ([occurrence], a recalled chorus being its second), the [line] (its index among the section's lines as written, every
 * piece in order) the page follows, and the [chord] of that line lit over its syllable (its index in the line's chords),
 * null where none is: in silence, or in a section whose chords do not match its grid's, which is followed from its
 * first line.
 */
@Immutable
data class SungHeard(val sung: Int, val occurrence: Int, val line: Int, val chord: Int?)

/** Each lyric section sung over a grid of a song matched to its grid's bars ([ChordProSungBars.of]), by its ordinal. */
@Immutable
class SongSungLines(private val bars: Map<Int, SungBars>) {

    /**
     * What is heard at [fraction] of the bar [heard], or null where it is no section's sung over a grid. Between two
     * chords, in a silence the grid holds, the line of the chord before is still the one followed.
     */
    fun heardAt(heard: SongHeardBar, fraction: Double): SungHeard? {
        val sung = heard.sung ?: return null
        val matched = bars[sung] ?: return SungHeard(sung = sung, occurrence = heard.occurrence, line = 0, chord = null)
        val chord = matched.chordAt(heard.index, fraction)
        val position = SungBarPosition(heard.index, fraction)
        val line = chord?.line ?: matched.chords.lastOrNull { it.from <= position }?.line ?: 0
        return SungHeard(sung = sung, occurrence = heard.occurrence, line = line, chord = chord?.chord)
    }

    companion object {

        /**
         * The sections of [song] sung over a grid, each by its directive's ordinal, matched to the grid its [plays] name:
         * the lines of every piece of the section as written, in order (a recalled chorus draws its copies, which are
         * these). A section whose chords do not match is left out.
         */
        fun of(song: ChordProSong, plays: List<SongPlay>): SongSungLines {
            val lines = song.blocks.filterIsInstance<ChordProBlock.Section>()
                .mapNotNull { section -> section.sungOver?.let { it.ordinal to section.lines } }
                .groupBy({ it.first }, { it.second })
            val bars = plays.mapNotNull { play -> play.sung?.let { it to play.grid.bars } }.toMap()
            return SongSungLines(
                bars.mapNotNull { (sung, played) -> lines[sung]?.let { ChordProSungBars.of(it.flatten(), played) }?.let { sung to it } }.toMap(),
            )
        }
    }
}

/**
 * How far into its bar the beat [beatIndex] of a bar of [beats] beats is heard, from 0 to under 1: where in a bar a chord
 * over a sung syllable is looked up ([SongSungLines.heardAt]). A short bar's beats count as the meter's.
 */
fun beatFractionOf(beatIndex: Int, beats: Int): Double = if (beats <= 0) 0.0 else (beatIndex.toDouble() / beats).coerceIn(0.0, MAX_FRACTION)

private const val MAX_FRACTION = 0.999
