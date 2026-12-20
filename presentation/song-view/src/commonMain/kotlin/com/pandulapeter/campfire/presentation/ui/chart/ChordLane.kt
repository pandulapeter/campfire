/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProGridRowBreaks
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProGridWriter
import com.pandulapeter.campfire.chordpro.grid.ChordProPlays
import com.pandulapeter.campfire.chordpro.grid.ChordProSectionTimings
import com.pandulapeter.campfire.chordpro.grid.GridLaneBar
import com.pandulapeter.campfire.chordpro.grid.GridSection
import com.pandulapeter.campfire.chordpro.grid.GridSectionTiming
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.grid.PlayedTab
import com.pandulapeter.campfire.chordpro.grid.PlayedTune
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.fits

/**
 * The draft's chord lane, a chart of its sections (its grids, as `ChordProGridSections` reads and edits them), and the
 * bars in the order they are heard, every section after the one before, by which the bar the loop plays is found among
 * the written ones. A bar is named by its index among [bars], every section's bars one after another. Each grid's tempo
 * and time signature are [timings], by its environment.
 */
@Immutable
data class ChordLane(
    val sections: List<GridSection>,
    private val heard: List<HeardBar>,
    val timings: List<GridSectionTiming> = emptyList(),
) {

    /** Every section's written bars, one after another. */
    val bars: List<GridLaneBar> = sections.flatMap { it.bars }

    private val sectionOfBar: List<Int> = sections.flatMapIndexed { index, section -> List(section.bars.size) { index } }

    /** The index among [sections] of the section the bar at [index] is in. */
    fun sectionOf(index: Int): Int? = sectionOfBar.getOrNull(index)

    private val firstBars: List<Int> = sections.runningFold(0) { first, section -> first + section.bars.size }

    /** The index among [bars] of the first bar of the section at [section]. */
    fun firstBarOf(section: Int): Int = firstBars[section.coerceIn(0, sections.size)]

    /**
     * The index among [bars] of each heard bar: a bar a `%` or a `%%` plays again is the sign's, and one heard while a
     * lyric section is sung over its grid is none, the section showing it, unless the grid is hidden: heard only under
     * the sections sung over it, it shows them being played through its bars.
     */
    private val heardLaneBars: List<Int?> = heard.map { played ->
        if (!played.isGrid) return@map null
        val section = sections.indexOfFirst { it.environment == played.environment }.takeIf { it >= 0 } ?: return@map null
        if (played.sung != null && !sections[section].isHidden) return@map null
        val index = sections[section].bars.indexOfFirst { it.line == played.line && it.bar == played.bar }.takeIf { it >= 0 } ?: return@map null
        firstBarOf(section) + index
    }

    /** The place among the heard bars where each of [bars] is heard last, -1 for a bar never heard at its own place. */
    private val lastHeard: List<Int> = IntArray(bars.size) { -1 }.also { last ->
        heardLaneBars.forEachIndexed { at, bar -> if (bar != null) last[bar] = at }
    }.toList()

    /**
     * The index among [bars] of the bar heard at the loop's bar [loopBar]: the arranger plays the heard bars round from
     * the loop's first, and a bar a `%` or a `%%` plays again is the sign's, so the sign's bar is lit. Null where nothing
     * is heard, and while a lyric section is sung over the bar's grid, unless that grid is hidden.
     */
    fun litBarOf(loopBar: Int): Int? = if (heard.isEmpty()) null else heardLaneBars[loopBar.mod(heard.size)]

    /**
     * Whether the bar lit at the loop's bar [loopBar] ([litBarOf]) is one the page follows on the Visual pane: a bar
     * heard where its grid is written. A hidden grid's bar lit under a lyric section played over it is not, since the
     * page keeps to the section's line heard rather than jumping to bars written elsewhere.
     */
    fun isFollowedAt(loopBar: Int): Boolean = litBarOf(loopBar) != null && heard[loopBar.mod(heard.size)].sung == null

    /**
     * Whether the loop, at its bar [loopBar], has played the bar at [index] for the last time on its way round: a bar a
     * later pass plays again is not played yet, and one never heard at its own place never is.
     */
    fun isBarPlayed(index: Int, loopBar: Int): Boolean {
        if (heard.isEmpty()) return false
        return lastHeard.getOrNull(index)?.let { it in 0 until loopBar.mod(heard.size) } == true
    }

    /** Whether the loop, at its bar [loopBar], has played every bar of the section at [section] that it plays ([isBarPlayed]). */
    fun isSectionPlayed(section: Int, loopBar: Int): Boolean {
        val heardBars = (firstBarOf(section) until firstBarOf(section + 1)).filter { lastHeard[it] >= 0 }
        return heardBars.isNotEmpty() && heardBars.all { isBarPlayed(it, loopBar) }
    }

    /**
     * How far the section at [section] has played at the loop's bar [loopBar], from 0 to 1: its bars heard before this
     * one, and [barFraction] of the one heard, over all it plays, every pass counted. With the bar heard counted whole it
     * moves bar by bar as the lit bar does and is whole on its last; with the bar's own fill it moves through the section
     * as evenly as that fill moves through the bar. Null while the bar heard is not one of its own (another section, a
     * lyric section sung over it).
     */
    fun progressOf(section: Int, loopBar: Int, barFraction: Float = 1f): Float? {
        if (heard.isEmpty()) return null
        val at = loopBar.mod(heard.size)
        val own = firstBarOf(section) until firstBarOf(section + 1)
        if (heardLaneBars[at]?.let { it in own } != true) return null
        val played = (0..at).count { heardLaneBars[it]?.let { bar -> bar in own } == true }
        return (played - 1 + barFraction.coerceIn(0f, 1f)) / heardLaneBars.count { it?.let { bar -> bar in own } == true }
    }

    /**
     * The pass of its section the loop's bar [loopBar] is heard on (1 for the first), where that section plays more than
     * once by its passes ([GridSection.passes]); null otherwise, a section writing repeats of its own included.
     */
    fun litPassOf(loopBar: Int): Int? {
        if (heard.isEmpty()) return null
        val at = loopBar.mod(heard.size)
        val environment = heard[at].environment
        val sung = heard[at].sung
        if (sung != null || !heard[at].isGrid) return null
        val section = sections.firstOrNull { it.environment == environment }?.takeIf { (it.passes ?: 1) > 1 } ?: return null
        var start = at
        while (start > 0 && heard[start - 1].environment == environment && heard[start - 1].sung == null && heard[start - 1].isGrid) start--
        return (at - start) / section.bars.size.coerceAtLeast(1) + 1
    }

    /**
     * The lyric section sung over a grid heard at the loop's bar [loopBar], by its directive's ordinal, and the pass of
     * its grid heard (1 for the first); null where a grid is heard at its own place, or nothing.
     */
    fun litSungOf(loopBar: Int): LitSung? {
        if (heard.isEmpty()) return null
        val played = heard[loopBar.mod(heard.size)]
        return played.sung?.let { LitSung(ordinal = it, pass = played.pass + 1) }
    }

    /** The text with the bar at [index] holding [cells], an edit of the bar's own. */
    fun withBar(text: String, index: Int, cells: List<List<String>>) =
        edit(index, text) { environment, bar -> ChordProGridWriter.withBar(text, environment, bar.line, bar.bar, cells) }

    /** The text with a copy of the bar at [index] after it, its cells as they are written. */
    fun withBarRepeated(text: String, index: Int) =
        edit(index, text) { environment, bar -> ChordProGridWriter.withBarAdded(text, environment, bar.line, bar.bar + 1, bar.cells) }

    /**
     * The text with a bar added after the last of the section at [section], holding the chord the section ends on (or the
     * one sounding before it): a new bar goes on with what was playing, rather than as a silence nobody asked for. It is
     * written in as many cells as the bar before it, so that it is drawn as one more of them.
     */
    fun withBarAdded(text: String, section: Int = sections.lastIndex): String {
        val environment = sections.getOrNull(section)?.environment ?: return text
        val end = firstBarOf(section) + sections[section].bars.size
        val cells = List(sections[section].bars.lastOrNull()?.cells?.size?.coerceAtLeast(1) ?: 1) { cell -> if (cell == 0) listOfNotNull(chordBefore(bars, end, 0)) else emptyList() }
        return ChordProGridSections.withBarAppended(text, environment, cells)
    }

    /**
     * The text without the bar at [index], and without its section where it was the section's last bar: a section is its
     * bars. The lane's last bar stays.
     */
    fun withBarRemoved(text: String, index: Int): String {
        val section = sectionOf(index) ?: return text
        if (sections[section].bars.size == 1) return withSectionRemoved(text, section)
        return edit(index, text) { environment, bar -> ChordProGridWriter.withBarRemoved(text, environment, bar.line, bar.bar) }
    }

    /** The text with the section at [section] named [label], or named nothing where that is null. */
    fun withLabel(text: String, section: Int, label: String?) =
        sections.getOrNull(section)?.let { ChordProGridSections.withLabel(text, it.environment, label) } ?: text

    /** The text with the section at [section] played [passes] times, where its repeats are not its own. */
    fun withPasses(text: String, section: Int, passes: Int) =
        sections.getOrNull(section)?.let { ChordProGridSections.withPasses(text, it.environment, passes) } ?: text

    /**
     * The text with a section named [label] at the lane's place [at] (0 before the first section, `sections.size` after
     * the last), of [NEW_SECTION_BARS] bars each holding the chord sounding where it lands, so it starts from what was
     * playing and every bar is there to be picked for; one added before the first holds the chord the lane opens on,
     * leading into it. It writes no tempo or time signature, playing in those in force there, and every other section
     * keeps its own ([ChordProGridSections.withSectionAddedBefore]).
     */
    fun withSectionAdded(text: String, at: Int, label: String?): String {
        val place = at.coerceIn(0, sections.size)
        val chord = chordBefore(bars, firstBarOf(place), 0) ?: bars.firstNotNullOfOrNull { bar -> bar.cells.firstOrNull { it.isNotEmpty() }?.first() }
        val added = List(NEW_SECTION_BARS) { listOf(listOfNotNull(chord)) }
        val next = sections.getOrNull(place) ?: return ChordProGridSections.withSectionAdded(text, after = null, label = label, bars = added)
        return ChordProGridSections.withSectionAddedBefore(text, before = next.environment, label = label, bars = added)
    }

    /**
     * The text with the section at [section] drawn and played at its own place in the song where [isShown], else hidden
     * ([GridSection.isHidden]): lent only to the lyric sections sung over it.
     */
    fun withShown(text: String, section: Int, isShown: Boolean) =
        sections.getOrNull(section)?.let { ChordProGridSections.withHidden(text, it.environment, isHidden = !isShown) } ?: text

    /** The text with a copy of the section at [section] right after it. */
    fun withSectionDuplicated(text: String, section: Int) =
        sections.getOrNull(section)?.let { ChordProGridSections.withSectionDuplicated(text, it.environment) } ?: text

    /**
     * The text with the section at [section] moved [offset] places on the lane, the ones it passes each one place back. A
     * grid the lane does not show (a strum row alone) is passed over with them, so a move always lands on the lane's place.
     */
    fun withSectionMoved(text: String, section: Int, offset: Int): String {
        val from = sections.getOrNull(section) ?: return text
        val to = sections.getOrNull(section + offset) ?: return text
        return ChordProGridSections.withSectionMoved(text, from.environment, to.environment - from.environment)
    }

    /**
     * The text with the section at [section] played at [bpm], every other section as it was; a section with a tempo of
     * its own goes back to the one in force before it where [bpm] is null ([ChordProSectionTimings.withTempo]).
     */
    fun withTempo(text: String, section: Int, bpm: Int?) = sections.getOrNull(section)?.let {
        ChordProSectionTimings.withTempo(text, it.environment, bpm?.toString(), songTempo = MetronomePattern.DEFAULT_BPM.toString())
    } ?: text

    /**
     * The text with the section at [section] played in [timeSignature], every other section as it was. A style the
     * section names that is not of the new meter (the text's own style of that name, else the built-in [builtInOf] reads
     * by that id) is taken away with it, so the section plays the song's style or the automatic one, as its head then
     * says, rather than a style its head names but the loop cannot play. A name that resolves to nothing is kept.
     */
    fun withTimeSignature(text: String, section: Int, timeSignature: TimeSignature, builtInOf: (id: String) -> BackingStyle?) =
        sections.getOrNull(section)?.let {
            val timed = ChordProSectionTimings.withTime(text, it.environment, timeSignature.toString(), songTime = TimeSignature.COMMON_TIME.toString())
            withStyleFitting(text, timed, section, timeSignature, builtInOf)
        } ?: text

    /**
     * [timed], which is [before] with its section at [section] now in [timeSignature], without the style that section names
     * where it is not of that meter, as [withTimeSignature] takes it away.
     */
    fun withStyleFitting(before: String, timed: String, section: Int, timeSignature: TimeSignature, builtInOf: (id: String) -> BackingStyle?): String {
        val named = sections.getOrNull(section) ?: return timed
        val style = named.styleName?.let { name -> ChordProBacking.styleIn(before, name) ?: builtInOf(name) }
        return if (style == null || style.fits(timeSignature)) timed else ChordProGridSections.withSectionStyle(timed, named.environment, null)
    }

    /** The text without the section at [section]; the writer keeps the last one. */
    fun withSectionRemoved(text: String, section: Int) =
        sections.getOrNull(section)?.let { ChordProGridSections.withSectionRemoved(text, it.environment) } ?: text

    private fun edit(index: Int, text: String, write: (environment: Int, bar: GridLaneBar) -> String): String {
        val bar = bars.getOrNull(index) ?: return text
        val section = sectionOf(index) ?: return text
        return write(sections[section].environment, bar)
    }
}

/**
 * A bar as it is heard, named by its grid, its line, and its index there, as the written bars name theirs, and the
 * ordinal of the lyric section's directive where it is heard sung over the grid (`SongPlay.sung`), else null, with the
 * pass of the grid it is heard in there (0 for the first, of the directive's `times`). A tab's bar ([isTab]) counts its
 * [environment] among the tabs, and an ABC tune's ([isTune]) among the tunes, apart from the grids, so that tab 0 or
 * tune 0 never lights grid 0's bars: the lane draws neither.
 */
@Immutable
data class HeardBar(
    val environment: Int,
    val line: Int,
    val bar: Int,
    val sung: Int? = null,
    val pass: Int = 0,
    val isTab: Boolean = false,
    val isTune: Boolean = false,
) {

    /** Whether it is a grid's bar, which the lane draws. */
    val isGrid: Boolean get() = !isTab && !isTune
}

/** A lyric section heard sung over a grid ([ChordLane.litSungOf]): its directive's [ordinal], and the [pass] heard. */
@Immutable
data class LitSung(val ordinal: Int, val pass: Int)

/**
 * The bars of [song] in the order the loop plays them: every play's, as `backingLoopOf` reads them, its tabs read for
 * [tabs], the reader the loop is handed (`BackingSource.tabs`), and its ABC tunes the loop's [tunes]
 * (`BackingSource.tunes`), or the two part at the first tab or tune played.
 */
fun heardBarsOf(song: ChordProSong, tabs: TabPlayer?, tunes: Map<Int, PlayableTune> = emptyMap()): List<HeardBar> = ChordProPlays.playsOf(song, tabs, tunes).flatMap { play ->
    val perPass = (play.bars.size / play.times.coerceAtLeast(1)).coerceAtLeast(1)
    val isTab = play.source is PlayedTab
    val isTune = play.source is PlayedTune
    play.bars.mapIndexed { index, bar -> HeardBar(play.source.environment, bar.line, bar.bar, play.sung, pass = index / perPass, isTab = isTab, isTune = isTune) }
}

/** How many bars a section added on the lane starts with: a row of a chart. */
private const val NEW_SECTION_BARS = ChordProGridRowBreaks.ROW_BARS

/**
 * The chord lane of [text]'s grids, or null where it has none. A grid where no chord sounds is a section of the lane like
 * any other, played with its drums and lit as it plays.
 */
fun chordLaneOf(text: String): ChordLane? = chordLaneOf(BackingDraftReading(text), tabs = null)

/**
 * [chordLaneOf] the text [reading] has read, its grids taken from the reading's one parse, heard with its tabs read for
 * [tabs] ([heardBarsOf]): the reader the loop lit by it plays them for, null where no tab is heard or none is lit; its
 * ABC tunes are [tunes], the loop's.
 */
fun chordLaneOf(reading: BackingDraftReading, tabs: TabPlayer?, tunes: Map<Int, PlayableTune> = emptyMap()): ChordLane? {
    val sections = reading.gridSections.filter { it.bars.isNotEmpty() }.takeIf { it.isNotEmpty() } ?: return null
    return ChordLane(sections = sections, heard = heardBarsOf(reading.song, tabs, tunes), timings = reading.sectionTimings)
}
