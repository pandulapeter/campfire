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
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProGrids
import com.pandulapeter.campfire.chordpro.grid.ChordProPlays
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.mapper.timeSignatureOf

/**
 * What a song's backing is on song details: the groove each of its grids plays ([grooves], by the grid's environment) and
 * each lyric section sung over a grid ([sungGrooves], by its directive's ordinal), the bars in the order the loop hears
 * them ([heard], by which the loop's bar is found among the drawn ones), the meter each grid plays in, which its grooves
 * are offered in ([timeSignatures], by the grid's environment, a section sung over a grid being in its grid's), and how
 * the chords of each section sung over a grid are heard ([sungLines]).
 */
@Immutable
data class SongGridBacking(
    val grooves: Map<Int, SongGridGroove>,
    val heard: List<SongHeardBar>,
    val timeSignatures: Map<Int, TimeSignature>,
    val sungGrooves: Map<Int, SongGridGroove> = emptyMap(),
    val sungLines: SongSungLines = SongSungLines(emptyMap()),
) {

    /** The meter the grid [environment] plays in, 4/4 where the song names none. */
    fun timeSignatureOf(environment: Int?): TimeSignature = environment?.let(timeSignatures::get) ?: TimeSignature.COMMON_TIME

    /** The meter the section whose directive is [sung] plays in: its grid's. */
    fun timeSignatureOfSung(sung: Int): TimeSignature = timeSignatureOf(heard.firstOrNull { it.sung == sung }?.environment)

    /** The bar heard at the loop's bar [loopBar], or null where the loop holds none. */
    fun heardAt(loopBar: Int): SongHeardBar? = heard.takeIf { it.isNotEmpty() }?.let { it[loopBar.mod(it.size)] }

    /**
     * The loop's bar the first of the grids [environments] starts at where it is written (not where a section is sung over
     * it), or null where none of them has a bar heard there.
     */
    fun firstBarOf(environments: List<Int>): Int? = heard.indexOfFirst { it.sung == null && it.environment in environments }.takeIf { it >= 0 }

    /** The loop's bar the section whose directive is [sung] starts at, or null where it plays nothing. */
    fun firstBarOfSung(sung: Int): Int? = heard.indexOfFirst { it.sung == sung }.takeIf { it >= 0 }

    /** The groove the section whose directive is [sung] plays, or null where it plays nothing. */
    fun grooveOfSung(sung: Int): SongGridGroove? = sungGrooves[sung]

    /** The groove of the grid the section whose directive is [sung] is sung over, which it plays unless it names its own. */
    fun gridGrooveOfSung(sung: Int): SongGridGroove? = heard.firstOrNull { it.sung == sung }?.environment?.let(grooves::get)
}

/**
 * A bar as it is heard, named by its grid, its written line, and its index there, as the drawn ones are, and, where it is
 * heard under a lyric section sung over the grid, that section's directive's ordinal ([sung]), so that the grid lights
 * only where it is heard: where [sung] is null.
 *
 * @param index The bar's index among its play's heard bars (`SongPlay.bars`, every pass of a grid a section's `times`
 *   repeats), which `SungBars` reads.
 * @param occurrence Which of the plays of [sung] it is in, from 0: a recalled chorus sung over a grid plays it again.
 */
@Immutable
data class SongHeardBar(val environment: Int, val line: Int, val bar: Int, val sung: Int? = null, val index: Int = 0, val occurrence: Int = 0)

/**
 * The groove one grid plays, as it plays it (`backingLoopOf`): its own where its start line names one that is there and
 * fits its meter ([isOwn]), else the song's where that fits it, else the automatic one ([name] null).
 *
 * @param name The groove's name as the picker lists it: a built-in's by its style's name, not its stored id.
 * @param style The grid's own groove as the picker marks it, with its [origin]: a built-in named by id is that built-in.
 */
@Immutable
data class SongGridGroove(
    val name: String?,
    val isOwn: Boolean,
    val style: BackingStyle?,
    val origin: GrooveOrigin?,
)

/**
 * The backing of [song] (the parsed [text], its grids as written), or null where no chord sounds in any of its grids,
 * which then has nothing to play. [builtIns] (`BackingGrooves.builtIns`) name a built-in by its style's name; until they
 * are read, such a groove is named by its id.
 */
fun songGridBackingOf(song: ChordProSong, text: String, builtIns: List<Pair<String, BackingStyle>>?): SongGridBacking? {
    val plays = ChordProPlays.playsOf(song)
    if (plays.none { play -> play.bars.any { bar -> bar.chords.any { it.name != null } } }) return null
    val grids = ChordProGrids.gridsOf(song)
    val timeSignatures = grids.associate { grid -> grid.environment to (timeSignatureOf(grid.time) ?: TimeSignature.COMMON_TIME) }
    fun resolved(name: String?, timeSignature: TimeSignature): SongGridGroove? {
        val trimmed = name?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        ChordProBacking.styleIn(text, trimmed)?.takeIf { it.fits(timeSignature) }?.let { own ->
            return SongGridGroove(name = own.name, isOwn = true, style = own.normalized(), origin = null)
        }
        val builtIn = builtIns?.firstOrNull { it.first == trimmed }?.second
        return when {
            builtIn != null -> builtIn.takeIf { it.fits(timeSignature) }?.let {
                SongGridGroove(name = it.name, isOwn = true, style = it.normalized(), origin = GrooveOrigin.BuiltIn(trimmed))
            }
            // Until the built-ins are read, a name the text does not define is taken for one by its id.
            builtIns == null -> SongGridGroove(name = trimmed, isOwn = true, style = null, origin = null)
            else -> null
        }
    }
    fun songsIn(timeSignature: TimeSignature) = resolved(ChordProBacking.styleNameOf(song.metadata), timeSignature)?.copy(isOwn = false)
        ?: SongGridGroove(name = null, isOwn = false, style = null, origin = null)
    val sectionGrooves = ChordProGridSections.groovesOf(text)
    val meterOf = { environment: Int -> timeSignatures[environment] ?: TimeSignature.COMMON_TIME }
    val gridGrooves = grids.associate { grid -> grid.environment to resolved(sectionGrooves.getOrNull(grid.environment), meterOf(grid.environment)) }
    return SongGridBacking(
        grooves = gridGrooves.mapValues { (environment, groove) -> groove ?: songsIn(meterOf(environment)) },
        heard = plays.flatMapIndexed { playIndex, play ->
            val occurrence = plays.subList(0, playIndex).count { it.sung != null && it.sung == play.sung }
            play.bars.mapIndexed { index, bar ->
                SongHeardBar(play.grid.environment, bar.line, bar.bar, sung = play.sung, index = index, occurrence = occurrence)
            }
        }.take(MAX_LOOP_BARS),
        timeSignatures = timeSignatures,
        // A section sung over a grid plays its directive's groove as its own, else the grid's, else the song's.
        sungGrooves = plays.mapNotNull { play ->
            val sung = play.sung ?: return@mapNotNull null
            val meter = meterOf(play.grid.environment)
            sung to (resolved(play.groove, meter) ?: gridGrooves[play.grid.environment]?.copy(isOwn = false) ?: songsIn(meter))
        }.toMap(),
        sungLines = SongSungLines.of(song, plays),
    )
}
