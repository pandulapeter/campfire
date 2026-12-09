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
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.metronome.api.model.TimeSignature

/**
 * What a song's backing is on song details: the groove each of its grids plays ([grooves], by the grid's environment),
 * the bars in the order the loop hears them ([heard], by which the loop's bar is found among the drawn ones), and the
 * meter the grooves are offered in ([timeSignature]).
 */
@Immutable
data class SongGridBacking(
    val grooves: Map<Int, SongGridGroove>,
    val heard: List<SongHeardBar>,
    val timeSignature: TimeSignature,
) {

    /** The bar heard at the loop's bar [loopBar], or null where the loop holds none. */
    fun heardAt(loopBar: Int): SongHeardBar? = heard.takeIf { it.isNotEmpty() }?.let { it[loopBar.mod(it.size)] }

    /** The loop's bar the first of the grids [environments] starts at, or null where none of them has a bar heard. */
    fun firstBarOf(environments: List<Int>): Int? = heard.indexOfFirst { it.environment in environments }.takeIf { it >= 0 }
}

/** A bar as it is heard, named by its grid, its written line, and its index there, as the drawn ones are. */
@Immutable
data class SongHeardBar(val environment: Int, val line: Int, val bar: Int)

/**
 * The groove one grid plays, as it plays it (`backingLoopOf`): its own where its start line names one that is there and
 * fits the meter ([isOwn]), else the song's, else the automatic one ([name] null).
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
    val grids = ChordProGrids.gridsOf(song)
    if (grids.none { grid -> grid.bars.any { bar -> bar.chords.any { it.name != null } } }) return null
    val timeSignature = grids.first().time?.let(TimeSignature::parse) ?: TimeSignature.COMMON_TIME
    fun resolved(name: String?): SongGridGroove? {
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
    val songs = resolved(ChordProBacking.styleNameOf(song.metadata))?.copy(isOwn = false)
        ?: SongGridGroove(name = null, isOwn = false, style = null, origin = null)
    val sectionGrooves = ChordProGridSections.groovesOf(text)
    return SongGridBacking(
        grooves = grids.associate { grid -> grid.environment to (resolved(sectionGrooves.getOrNull(grid.environment)) ?: songs) },
        heard = grids.flatMap { grid -> grid.bars.map { SongHeardBar(grid.environment, it.line, it.bar) } },
        timeSignature = timeSignature,
    )
}
