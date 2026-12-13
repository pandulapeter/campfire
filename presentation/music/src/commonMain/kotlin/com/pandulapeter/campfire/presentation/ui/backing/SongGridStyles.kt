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
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.data.model.style.StyleOrigin
import com.pandulapeter.campfire.metronome.api.model.TimeSignature

/**
 * What a song's backing is as its page plays it: the style each of its grids plays ([styles], by the grid's environment) and
 * each lyric section sung over a grid ([sungStyles], by its directive's ordinal), the bars in the order the loop hears
 * them ([heard], by which the loop's bar is found among the drawn ones), the meter each grid plays in, which its styles
 * are offered in ([timeSignatures], by the grid's environment, a section sung over a grid being in its grid's), and how
 * the chords of each section sung over a grid are heard ([sungLines]).
 */
@Immutable
data class SongGridBacking(
    val styles: Map<Int, SongGridStyle>,
    val heard: List<SongHeardBar>,
    val timeSignatures: Map<Int, TimeSignature>,
    val sungStyles: Map<Int, SongGridStyle> = emptyMap(),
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
    fun firstBarOf(environments: List<Int>): Int? = heard.indexOfFirst { it.isGridAtPlace && it.environment in environments }.takeIf { it >= 0 }

    /** The loop's bar the section whose directive is [sung] starts at, or null where it plays nothing. */
    fun firstBarOfSung(sung: Int): Int? = heard.indexOfFirst { it.sung == sung }.takeIf { it >= 0 }

    /** The style the section whose directive is [sung] plays, or null where it plays nothing. */
    fun styleOfSung(sung: Int): SongGridStyle? = sungStyles[sung]

    /** The style of the grid the section whose directive is [sung] is sung over, which it plays unless it names its own. */
    fun gridStyleOfSung(sung: Int): SongGridStyle? = heard.firstOrNull { it.sung == sung }?.environment?.let(styles::get)
}

/**
 * A bar as it is heard, named by its grid, its written line, and its index there, as the drawn ones are, and, where it is
 * heard under a lyric section sung over the grid, that section's directive's ordinal ([sung]), so that the grid lights
 * only where it is heard: [isGridAtPlace].
 *
 * @param index The bar's index among its play's heard bars (`SongPlay.bars`, every pass of a grid a section's `times`
 *   repeats), which `SungBars` reads; a tab's, its heard bar (`PlayableTab.bars`), whose moments say when its notes sound.
 * @param occurrence Which of the plays of [sung] it is in, from 0: a recalled chorus sung over a grid plays it again.
 * @param isTab Whether it is a tab's bar, [environment] then counting the tabs (`PlayableTab.environment`), apart from
 *   the grids, and [line] being its first staff line among its tab's lines (`TabPlayedBar.lines`), [bar] its index in its
 *   system.
 */
@Immutable
data class SongHeardBar(
    val environment: Int,
    val line: Int,
    val bar: Int,
    val sung: Int? = null,
    val index: Int = 0,
    val occurrence: Int = 0,
    val isTab: Boolean = false,
) {

    /** Whether it is heard where its grid is written: neither sung over nor a tab's. What lights a grid's bar. */
    val isGridAtPlace: Boolean get() = sung == null && !isTab
}

/**
 * The style one grid plays, as it plays it (`backingLoopOf`): its own where its style line names one that is there and
 * fits its meter ([isOwn]), else the song's where that fits it, else the automatic one ([name] null).
 *
 * @param name The style's name as the picker lists it: a built-in's by its style's name, not its stored id.
 * @param style The grid's own style as the picker marks it, with its [origin]: a built-in named by id is that built-in.
 */
@Immutable
data class SongGridStyle(
    val name: String?,
    val isOwn: Boolean,
    val style: BackingStyle?,
    val origin: StyleOrigin?,
)

/**
 * The backing of [song] (the parsed [text], its grids as written), or null where no chord sounds in any of its grids,
 * which then has nothing to play. [builtIns] (`BackingStyles.builtIns`) name a built-in by its style's name; until they
 * are read, such a style is named by its id. No tab plays in it: the song editor's, whose loop reads none.
 */
fun songGridBackingOf(song: ChordProSong, text: String, builtIns: List<Pair<String, BackingStyle>>?): SongGridBacking? =
    songBackingPlaysOf(song, text, tabs = null)?.let { songGridBackingOf(it, builtIns) }

/** The backing [plays] make with [builtIns] (`BackingStyles.builtIns`), see [songGridBackingOf]: only the styles' names resolved. */
fun songGridBackingOf(plays: SongBackingPlays, builtIns: List<Pair<String, BackingStyle>>?): SongGridBacking {
    fun resolved(name: String?, timeSignature: TimeSignature): SongGridStyle? {
        val trimmed = name?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        ChordProBacking.styleNamed(plays.styles, trimmed)?.takeIf { it.fits(timeSignature) }?.let { own ->
            return SongGridStyle(name = own.name, isOwn = true, style = own.normalized(), origin = null)
        }
        val builtIn = builtIns?.firstOrNull { it.first == trimmed }?.second
        return when {
            builtIn != null -> builtIn.takeIf { it.fits(timeSignature) }?.let {
                SongGridStyle(name = it.name, isOwn = true, style = it.normalized(), origin = StyleOrigin.BuiltIn(trimmed))
            }
            // Until the built-ins are read, a name the text does not define is taken for one by its id.
            builtIns == null -> SongGridStyle(name = trimmed, isOwn = true, style = null, origin = null)
            else -> null
        }
    }
    fun songsIn(timeSignature: TimeSignature) = resolved(plays.songStyle, timeSignature)?.copy(isOwn = false)
        ?: SongGridStyle(name = null, isOwn = false, style = null, origin = null)
    val meterOf = { environment: Int -> plays.timeSignatures[environment] ?: TimeSignature.COMMON_TIME }
    val gridStyles = plays.gridStyles.mapValues { (environment, name) -> resolved(name, meterOf(environment)) }
    return SongGridBacking(
        styles = gridStyles.mapValues { (environment, style) -> style ?: songsIn(meterOf(environment)) },
        heard = plays.heard,
        timeSignatures = plays.timeSignatures,
        // A section sung over a grid plays its directive's style as its own, else the grid's, else the song's.
        sungStyles = plays.sungStyles.associate { sung ->
            val meter = meterOf(sung.environment)
            sung.sung to (resolved(sung.styleName, meter) ?: gridStyles[sung.environment]?.copy(isOwn = false) ?: songsIn(meter))
        },
        sungLines = plays.sungLines,
    )
}
