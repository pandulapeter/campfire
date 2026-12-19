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
import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.chordpro.grid.PlayedTab
import com.pandulapeter.campfire.chordpro.grid.PlayedTune
import com.pandulapeter.campfire.chordpro.grid.SongPlay
import com.pandulapeter.campfire.chordpro.grid.SungBarPosition
import com.pandulapeter.campfire.chordpro.grid.SungBars
import com.pandulapeter.campfire.chordpro.grid.SungChord
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat

/**
 * What is heard in a lyric section sung over a grid: the section's directive's ordinal [sung], which of its plays it is
 * ([occurrence], a recalled chorus being its second), the [line] (its index among the section's lines as written, every
 * piece in order) the page follows, the [chord] of that line lit over its syllable (its index in the line's chords),
 * and the [words] sung to it, both null where none is: in silence, or in a section whose chords do not match its grid's,
 * which is followed from its first line.
 */
@Immutable
data class SungHeard(val sung: Int, val occurrence: Int, val line: Int, val chord: Int?, val words: SungWords? = null)

/**
 * Each lyric section sung over a grid of a song matched to its grid's bars ([ChordProSungBars.of]), by its ordinal, with
 * the words of each of its chords ([sungWordsOf]), and the pickups of each play that has some where the play before it
 * sounds them ([pickups], by that play: [SungPlayKey]), else the words it opens with before its first chord ([leadIns],
 * by that play too).
 */
@Immutable
class SongSungLines(
    private val bars: Map<Int, SungBars>,
    private val words: Map<Int, List<SungWords>> = emptyMap(),
    private val pickups: Map<SungPlayKey, SungPickupsHeard> = emptyMap(),
    private val leadIns: Map<SungPlayKey, SungLeadInHeard> = emptyMap(),
) {

    /**
     * What is heard at [fraction] of the bar [heard], or null where it is no section's sung over a grid. Between two
     * chords, in a silence the grid holds, the line of the chord before is still the one followed. The pickups of the
     * next section heard over the end of this play are that section's ([ChordProSungBars.pickupsHeard]), and so are the
     * words it opens with before its first chord ([SungLeadInHeard]), so the page moves on to it as they are sung.
     */
    fun heardAt(heard: SongHeardBar, fraction: Double): SungHeard? {
        (pickupHeardAt(heard, fraction) ?: leadInHeardAt(heard, fraction))?.let { return it }
        val sung = heard.sung ?: return null
        val matched = bars[sung] ?: return SungHeard(sung = sung, occurrence = heard.occurrence, line = 0, chord = null)
        val position = SungBarPosition(heard.index, fraction)
        val index = matched.chords.indexOfFirst { position >= it.from && position < it.until }
        val chord = matched.chords.getOrNull(index)
        val line = chord?.line ?: matched.chords.lastOrNull { it.from <= position }?.line ?: 0
        return SungHeard(sung = sung, occurrence = heard.occurrence, line = line, chord = chord?.chord, words = words[sung]?.getOrNull(index))
    }

    private fun pickupHeardAt(heard: SongHeardBar, fraction: Double): SungHeard? {
        val next = pickups[SungPlayKey(heard.environment, heard.sung, heard.occurrence, heard.isTab, heard.isTune)] ?: return null
        val position = SungBarPosition(heard.index, fraction)
        val index = next.chords.indexOfFirst { position >= it.from && position < it.until }.takeIf { it >= 0 } ?: return null
        val chord = next.chords[index]
        return SungHeard(sung = next.sung, occurrence = next.occurrence, line = chord.line, chord = chord.chord, words = next.words.getOrNull(index))
    }

    private fun leadInHeardAt(heard: SongHeardBar, fraction: Double): SungHeard? {
        val next = leadIns[SungPlayKey(heard.environment, heard.sung, heard.occurrence, heard.isTab, heard.isTune)] ?: return null
        if (SungBarPosition(heard.index, fraction) < next.from) return null
        return SungHeard(sung = next.sung, occurrence = next.occurrence, line = next.words.from.line, chord = null, words = next.words)
    }

    companion object {

        /**
         * The sections of [song] sung over a grid, each by its directive's ordinal, matched to the grid its [plays] name:
         * the lines of every piece of the section as written, in order (a recalled chorus draws its copies, which are
         * these). A section whose chords do not match is left out; a play whose section has pickups lights them over the
         * end of the play before it, where that sounds them, and one whose section opens with words before its first
         * chord lights those there ([leadInFrom]).
         */
        fun of(song: ChordProSong, plays: List<SongPlay>): SongSungLines {
            val lines = song.blocks.filterIsInstance<ChordProBlock.Section>()
                .mapNotNull { section -> section.sungOver?.let { it.ordinal to section.lines } }
                .groupBy({ it.first }, { it.second })
            val bars = plays.mapNotNull { play -> play.sung?.let { it to play.bars } }.toMap()
            val matched = bars.mapNotNull { (sung, played) ->
                lines[sung]?.flatten()?.let { sectionLines -> ChordProSungBars.of(sectionLines, played)?.let { sung to (sectionLines to it) } }
            }.toMap()
            val seen = mutableMapOf<Int, Int>()
            val occurrences = plays.map { play -> play.sung?.let { sung -> seen.getOrElse(sung) { 0 }.also { seen[sung] = it + 1 } } ?: 0 }
            val pickups = plays.indices.drop(1).mapNotNull { index ->
                val sung = plays[index].sung ?: return@mapNotNull null
                val (sectionLines, sungBars) = matched[sung]?.takeIf { it.second.pickups.isNotEmpty() } ?: return@mapNotNull null
                val before = plays[index - 1]
                val chords = ChordProSungBars.pickupsHeard(sungBars.pickups, before.bars) ?: return@mapNotNull null
                SungPlayKey(before.source.environment, before.sung, occurrences[index - 1], before.source is PlayedTab, before.source is PlayedTune) to
                    SungPickupsHeard(sung = sung, occurrence = occurrences[index], chords = chords, words = pickupWordsOf(sectionLines, sungBars))
            }.toMap()
            val leadIns = plays.indices.drop(1).mapNotNull { index ->
                val sung = plays[index].sung ?: return@mapNotNull null
                val words = matched[sung]?.let { (sectionLines, sungBars) -> leadInWordsOf(sectionLines, sungBars) } ?: return@mapNotNull null
                val before = plays[index - 1]
                SungPlayKey(before.source.environment, before.sung, occurrences[index - 1], before.source is PlayedTab, before.source is PlayedTune) to
                    SungLeadInHeard(sung = sung, occurrence = occurrences[index], from = leadInFrom(before.bars) ?: return@mapNotNull null, words = words)
            }.toMap()
            return SongSungLines(
                bars = matched.mapValues { it.value.second },
                words = matched.mapValues { (_, match) -> sungWordsOf(match.first, match.second) },
                pickups = pickups,
                leadIns = leadIns,
            )
        }

        /**
         * From where in [bars], the play before, the next section's words before its first chord are heard, until the
         * play's end: the last chord struck after the downbeat of its last bar (the turnaround they are sung over), else
         * the second half of that bar, which the play's last chord still sounds through. The grid says nothing finer, and
         * a word or two before a downbeat rarely take more. Null where the play has no bar.
         */
        private fun leadInFrom(bars: List<GridPlayedBar>): SungBarPosition? {
            val last = bars.lastOrNull() ?: return null
            val struck = last.chordSpans.lastOrNull()?.start?.takeIf { it > 0.0 }
            return SungBarPosition(bars.lastIndex, struck ?: LEAD_IN_FRACTION)
        }
    }
}

/**
 * A play as [SongHeardBar] names its bars: its grid's or, where [isTab], its tab's, or, where [isTune], its tune's
 * [environment], its section's [sung], and its [occurrence].
 */
@Immutable
data class SungPlayKey(val environment: Int, val sung: Int?, val occurrence: Int, val isTab: Boolean = false, val isTune: Boolean = false)

/**
 * The pickups of the section [sung] (its play [occurrence]) heard over the end of the play before it: each one's
 * [chords] in that play's bars ([ChordProSungBars.pickupsHeard]), and its [words].
 */
@Immutable
data class SungPickupsHeard(val sung: Int, val occurrence: Int, val chords: List<SungChord>, val words: List<SungWords>)

/**
 * The words the section [sung] (its play [occurrence]) opens with before its first chord, heard over the end of the play
 * before it: [from] there in that play's bars until its end, no chord of the section's lit with them.
 */
@Immutable
data class SungLeadInHeard(val sung: Int, val occurrence: Int, val from: SungBarPosition, val words: SungWords)

/**
 * How far into its bar the beat [beatIndex] of a bar of [beats] beats is heard, from 0 to under 1: where in a bar a chord
 * over a sung syllable is looked up ([SongSungLines.heardAt]), for a bar as long as its meter; a bar of the loop is read
 * by the loop's own (`BackingLoop?.beatFractionOf`).
 */
fun beatFractionOf(beatIndex: Int, beats: Int): Double = if (beats <= 0) 0.0 else (beatIndex.toDouble() / beats).coerceIn(0.0, MAX_FRACTION)

/**
 * How far into its bar [beat], heard at the loop's bar [loopBar], is ([beatFractionOf]), counted in the bar's own beats:
 * a short bar (`Accompaniment.shortBars`, a chart's bar of fewer beats, a tune's short last bar) ends at its last beat
 * rather than part of the way through, as its chords are spread over its own cells, and a pickup's beats
 * (`Accompaniment.pickupBars`) are the end of the meter's, as the engine clicks them. The meter's beats where there is
 * no loop or no bar of it to read, which a held beat, its bar's first, needs no more.
 */
fun BackingLoop?.beatFractionOf(loopBar: Int?, beat: MetronomeBeat): Double {
    val meterBeats = beat.timeSignature.beats
    val accompaniment = this?.accompaniment?.takeIf { it.bars > 0 && loopBar != null } ?: return beatFractionOf(beat.beatIndex, meterBeats)
    val bar = checkNotNull(loopBar).mod(accompaniment.bars)
    val beats = accompaniment.shortBars[bar]?.takeIf { it in 1 until meterBeats } ?: meterBeats
    val firstBeat = if (bar in accompaniment.pickupBars) meterBeats - beats else 0
    return beatFractionOf(beat.beatIndex - firstBeat, beats)
}

private const val MAX_FRACTION = 0.999

private const val LEAD_IN_FRACTION = 0.5
