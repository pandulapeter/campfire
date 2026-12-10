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
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.mapper.timeSignatureOf

/**
 * What a song's backing plays that the built-in grooves have no say in ([songBackingPlaysOf]): the costly part of its
 * [SongGridBacking], the matching of its sections sung over a grid to their bars above all, so it is built with the song's
 * model, away from the main thread and kept with it, leaving only the grooves' names to resolve where the page is drawn
 * ([songGridBackingOf]).
 *
 * @param gridGrooves The groove each grid's own groove line names (null for none), by its environment, in the song's order.
 * @param songGroove The groove the song names as its own (`ChordProBacking.styleNameOf`).
 * @param sungGrooves The groove each lyric section sung over a grid names, with the grid it is sung over, in the order of
 *   their plays.
 * @param styles The song's own grooves by their names (`ChordProBacking.stylesByNameIn`), read once for every lookup.
 */
@Immutable
data class SongBackingPlays(
    val heard: List<SongHeardBar>,
    val timeSignatures: Map<Int, TimeSignature>,
    val sungLines: SongSungLines,
    val gridGrooves: Map<Int, String?>,
    val songGroove: String?,
    val sungGrooves: List<SungGroove>,
    val styles: Map<String, BackingStyle>,
) {

    /** The groove [groove] a lyric section sung over a grid names (null for none), its directive being [sung], and its grid's [environment]. */
    @Immutable
    data class SungGroove(val sung: Int, val environment: Int, val groove: String?)
}

/**
 * The part of the backing of [song] (the parsed [text], its grids as written) the built-in grooves have no say in, or null
 * where no chord sounds in any of its grids, which then has nothing to play.
 */
fun songBackingPlaysOf(song: ChordProSong, text: String): SongBackingPlays? {
    val plays = ChordProPlays.playsOf(song)
    if (plays.none { play -> play.bars.any { bar -> bar.chords.any { it.name != null } } }) return null
    val grids = ChordProGrids.gridsOf(song)
    val sectionGrooves = ChordProGridSections.groovesOf(text)
    return SongBackingPlays(
        heard = plays.flatMapIndexed { playIndex, play ->
            val occurrence = plays.subList(0, playIndex).count { it.sung != null && it.sung == play.sung }
            play.bars.mapIndexed { index, bar ->
                SongHeardBar(play.grid.environment, bar.line, bar.bar, sung = play.sung, index = index, occurrence = occurrence)
            }
        }.take(MAX_LOOP_BARS),
        timeSignatures = grids.associate { grid -> grid.environment to (timeSignatureOf(grid.time) ?: TimeSignature.COMMON_TIME) },
        sungLines = SongSungLines.of(song, plays),
        gridGrooves = grids.associate { grid -> grid.environment to sectionGrooves.getOrNull(grid.environment) },
        songGroove = ChordProBacking.styleNameOf(song),
        sungGrooves = plays.mapNotNull { play -> play.sung?.let { SongBackingPlays.SungGroove(it, play.grid.environment, play.groove) } },
        styles = ChordProBacking.stylesByNameIn(text),
    )
}
