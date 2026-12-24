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
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.tabs.PlayableTab
import com.pandulapeter.campfire.data.model.style.StyleOrigin
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.mapper.timeSignatureOf

/**
 * What a song's backing is as its page plays it: the style each of its grids plays ([styles], by the grid's environment) and
 * each lyric section sung over a grid ([sungStyles], by its directive's ordinal), the bars in the order the loop hears
 * them ([heard], by which the loop's bar is found among the drawn ones), the meter each grid plays in, which its styles
 * are offered in ([timeSignatures], by the grid's environment), and each section sung over a grid ([sungTimeSignatures],
 * the one in force at the section), how the chords of each section sung over a grid are heard ([sungLines]), and each
 * tab, played at its place or not ([tabs], by its environment), with the style it plays ([tabStyles]: its own, else the
 * song's, as a grid's), offered a play only where [areTabsHeard] and one of its bars sounds ([PlayableTab.hasReadableBar]).
 */
@Immutable
data class SongGridBacking(
    val styles: Map<Int, SongGridStyle>,
    val heard: List<SongHeardBar>,
    val timeSignatures: Map<Int, TimeSignature>,
    val sungTimeSignatures: Map<Int, TimeSignature> = emptyMap(),
    val sungStyles: Map<Int, SongGridStyle> = emptyMap(),
    val sungLines: SongSungLines = SongSungLines(emptyMap()),
    val tabs: Map<Int, PlayableTab> = emptyMap(),
    val tabStyles: Map<Int, SongGridStyle> = emptyMap(),
    val areTabsHeard: Boolean = false,
    val tunes: Map<Int, PlayableTune> = emptyMap(),
    val tuneTexts: Map<String, SongBackingPlays.TuneText> = emptyMap(),
    val tuneStyles: Map<Int, SongGridStyle> = emptyMap(),
) {

    /**
     * The tune the backing hears written as [text] (`WrittenTune.text` or a piece the page draws it as, the lines around
     * it not counted), or null where it hears none so written. Two tunes written alike are found as the first.
     */
    fun tuneWritten(text: String): Int? = tuneTexts[text.trim()]?.environment

    /** The loop's bar the tune written as [text] starts at, or null where the song plays it nowhere. */
    fun firstBarOfTune(text: String): Int? {
        val environment = tuneWritten(text) ?: return null
        return heard.indexOfFirst { it.isTune && it.sung == null && it.environment == environment }.takeIf { it >= 0 }
    }

    /** The meter the tune written as [text] plays in: its own. */
    fun timeSignatureOfTune(text: String): TimeSignature = timeSignatureOf(tuneWritten(text)?.let(tunes::get)?.time) ?: TimeSignature.COMMON_TIME

    /** The style the tune written as [text] plays (its own, else the song's, as a grid's), or null where it plays nothing. */
    fun styleOfTune(text: String): SongGridStyle? = tuneWritten(text)?.let(tuneStyles::get)?.takeIf { firstBarOfTune(text) != null }

    /** The meter the grid [environment] plays in, 4/4 where the song names none. */
    fun timeSignatureOf(environment: Int?): TimeSignature = environment?.let(timeSignatures::get) ?: TimeSignature.COMMON_TIME

    /** The meter the section whose directive is [sung] plays in: its grid's, its tab's, or its tune's. */
    fun timeSignatureOfSung(sung: Int): TimeSignature = heard.firstOrNull { it.sung == sung }.let {
        when {
            it?.isTab == true -> timeSignatureOfTab(it.environment)
            it?.isTune == true -> timeSignatureOf(tunes[it.environment]?.time) ?: TimeSignature.COMMON_TIME
            else -> sungTimeSignatures[sung] ?: timeSignatureOf(it?.environment)
        }
    }

    /** The bar heard at the loop's bar [loopBar], or null where the loop holds none. */
    fun heardAt(loopBar: Int): SongHeardBar? = heard.takeIf { it.isNotEmpty() }?.let { it[loopBar.mod(it.size)] }

    /**
     * What is sung at [bar], [fraction] of the way through it ([SongSungLines.heardAt]), or nothing while the tab
     * [tabAlone] loops alone: its last bars would otherwise light the words a section sung after its place in the song
     * opens with, which no section sings over a tab's own loop. [sungLines] are handed where the words are read anew while
     * the rest of the backing is kept.
     */
    fun sungHeardAt(bar: SongHeardBar, fraction: Double, tabAlone: Int?, sungLines: SongSungLines = this.sungLines): SungHeard? =
        if (tabAlone != null) null else sungLines.heardAt(bar, fraction)

    /** The bar heard at the loop's bar [loopBar]: of the song's loop, or of the tab [tabAlone] looping alone ([heardOfTab]). */
    fun heardAt(loopBar: Int, tabAlone: Int?): SongHeardBar? =
        if (tabAlone == null) heardAt(loopBar) else heardOfTab(tabAlone).takeIf { it.isNotEmpty() }?.let { it[loopBar.mod(it.size)] }

    /**
     * The loop's bar the first of the grids [environments] starts at where it is written (not where a section is sung over
     * it), or null where none of them has a bar heard there.
     */
    fun firstBarOf(environments: List<Int>): Int? = heard.indexOfFirst { it.isGridAtPlace && it.environment in environments }.takeIf { it >= 0 }

    /**
     * The loop's bar the first of the grids [environments] is heard at, wherever that is: where it is written, or under a
     * section sung over it, which is the only place a hidden grid is heard.
     */
    fun firstBarHeardOf(environments: List<Int>): Int? = heard.indexOfFirst { it.isGrid && it.environment in environments }.takeIf { it >= 0 }

    /**
     * The loop's bar the section whose directive is [sung] starts at, its play [occurrence] (a recall's) where given, else
     * its first; null where it plays nothing. Its first play starts at what is written above its words and played before
     * them ([SongHeardBar.opens]); a recall sings only the words, what is written above them being heard once.
     */
    fun firstBarOfSung(sung: Int, occurrence: Int? = null): Int? {
        val first = heard.indexOfFirst { it.sung == sung && (occurrence == null || it.occurrence == occurrence) }.takeIf { it >= 0 } ?: return null
        if (heard[first].occurrence != 0) return first
        return heard.indexOfFirst { it.opens == sung }.takeIf { it in 0 until first } ?: first
    }

    /** The style the section whose directive is [sung] plays, or null where it plays nothing. */
    fun styleOfSung(sung: Int): SongGridStyle? = sungStyles[sung]

    /**
     * The style the tab [environment] plays, or null where it has none to name: no such tab, or, where its notes are heard,
     * none of its bars sounds, so that it is offered no play.
     */
    fun styleOfTab(environment: Int): SongGridStyle? =
        tabStyles[environment]?.takeIf { !areTabsHeard || tabs[environment]?.hasReadableBar == true }

    /** The meter the tab [environment] plays in: the `{time}` in force at its first line, 4/4 where none is. */
    fun timeSignatureOfTab(environment: Int): TimeSignature = timeSignatureOf(tabs[environment]?.time) ?: TimeSignature.COMMON_TIME

    /** The loop's bar the first of the tabs [environments] starts at where the song plays it at its place, or null where it plays none. */
    fun firstBarOfTabs(environments: List<Int>): Int? = heard.indexOfFirst { it.isTab && it.sung == null && it.environment in environments }.takeIf { it >= 0 }

    /** The first of the tabs [environments] a bar of sounds, the one looped alone where the song plays none of them; null for none. */
    fun firstPlayableTabOf(environments: List<Int>): Int? = environments.firstOrNull { tabs[it]?.hasReadableBar == true }

    /** The bars of the tab [environment] looping alone (`SongBackingPlayback.playTab`), named as the song's are. */
    fun heardOfTab(environment: Int): List<SongHeardBar> = heardOfTabs[environment].orEmpty()

    /** Read on every beat a tab loops alone, so built once. */
    private val heardOfTabs by lazy {
        tabs.mapValues { (environment, tab) ->
            tab.bars.mapIndexed { index, bar -> SongHeardBar(environment = environment, line = bar.lines.first, bar = bar.bar, index = index, isTab = true) }
        }
    }

    /**
     * The style of the grid, the tab, or the tune the section whose directive is [sung] is sung over, which it plays unless
     * it names its own.
     */
    fun gridStyleOfSung(sung: Int): SongGridStyle? = heard.firstOrNull { it.sung == sung }?.let {
        when {
            it.isTab -> tabStyles[it.environment]
            it.isTune -> tuneStyles[it.environment]
            else -> styles[it.environment]
        }
    }

    /**
     * The name of each of the song's own styles in the order the backing first plays it, null standing for the automatic
     * style; a built-in named by its id alone, which the song does not hold, is left out.
     */
    fun styleNamesInPlayOrder(): List<String?> = heard
        .mapNotNull { bar ->
            when {
                bar.sung != null -> sungStyles[bar.sung]
                bar.isTab -> tabStyles[bar.environment]
                bar.isTune -> tuneStyles[bar.environment]
                else -> styles[bar.environment]
            }
        }
        .filter { it.origin == null }
        .map { it.style?.name ?: it.name }
        .distinct()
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
 * @param isTune Whether it is an ABC tune's bar, [environment] then counting the tunes (`PlayableTune.environment`).
 * @param opens For a bar heard at its place above the words of a section sung over a grid, a tab, or a tune, that
 *   section's directive's ordinal (`SongPlay.opens`).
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
    val isTune: Boolean = false,
    val opens: Int? = null,
) {

    /** Whether it is heard where its grid is written: neither sung over nor a tab's or a tune's. What lights a grid's bar. */
    val isGridAtPlace: Boolean get() = sung == null && isGrid

    /** Whether it is a grid's bar, wherever it is heard: tabs and tunes count their environments apart from the grids. */
    val isGrid: Boolean get() = !isTab && !isTune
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
 * are read, such a style is named by its id. Its tabs are read for [tabs], the reader its loop is handed
 * (`BackingSource.tabs`), so that the loop's bar names the same bar here; null hears none. Its ABC tunes are [tunes], the
 * loop's (`BackingSource.tunes`), for the same reason.
 */
fun songGridBackingOf(
    song: ChordProSong,
    text: String,
    builtIns: List<Pair<String, BackingStyle>>?,
    tabs: TabPlayer?,
    tunes: Map<Int, PlayableTune> = emptyMap(),
): SongGridBacking? = songBackingPlaysOf(song, text, tabs, tunes)?.let { songGridBackingOf(it, builtIns) }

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
    val tuneMeterOf = { environment: Int -> timeSignatureOf(plays.tunes[environment]?.time) ?: TimeSignature.COMMON_TIME }
    val ownTuneStyles = plays.tunes.keys.associateWith { environment -> resolved(plays.tuneStyles[environment], tuneMeterOf(environment)) }
    return SongGridBacking(
        styles = gridStyles.mapValues { (environment, style) -> style ?: songsIn(meterOf(environment)) },
        heard = plays.heard,
        timeSignatures = plays.timeSignatures,
        sungTimeSignatures = plays.sungTimeSignatures,
        // A section sung over a grid plays its directive's style as its own, else the grid's, else the song's; one sung
        // over a tab its directive's, else the tab's (both already in its play's name), else the song's, as the tab does; one
        // sung over a tune its directive's, else the tune's, else the song's, as over a grid.
        sungStyles = plays.sungStyles.associate { sung ->
            if (sung.isTune) {
                val meter = tuneMeterOf(sung.environment)
                return@associate sung.sung to (resolved(sung.styleName, meter) ?: ownTuneStyles[sung.environment]?.copy(isOwn = false) ?: songsIn(meter))
            }
            if (sung.isTab) {
                val meter = plays.tabs.firstOrNull { it.environment == sung.environment }?.time?.let(::timeSignatureOf) ?: TimeSignature.COMMON_TIME
                return@associate sung.sung to (resolved(sung.styleName, meter) ?: songsIn(meter))
            }
            val meter = plays.sungTimeSignatures[sung.sung] ?: meterOf(sung.environment)
            sung.sung to (resolved(sung.styleName, meter) ?: gridStyles[sung.environment]?.copy(isOwn = false) ?: songsIn(meter))
        },
        sungLines = plays.sungLines,
        tabs = plays.tabs.associateBy { it.environment },
        tabStyles = plays.tabs.associate { tab ->
            val meter = timeSignatureOf(tab.time) ?: TimeSignature.COMMON_TIME
            tab.environment to (resolved(tab.style, meter) ?: songsIn(meter))
        },
        areTabsHeard = plays.areTabsHeard,
        tunes = plays.tunes,
        tuneTexts = plays.tuneTexts,
        // A tune plays its own style where it fits its meter, else the song's, as a grid does.
        tuneStyles = plays.tunes.mapValues { (environment, _) -> ownTuneStyles[environment] ?: songsIn(tuneMeterOf(environment)) },
    )
}
