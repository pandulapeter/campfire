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
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProGrids
import com.pandulapeter.campfire.chordpro.grid.ChordProPlays
import com.pandulapeter.campfire.chordpro.grid.ChordProTunes
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.grid.PlayedGrid
import com.pandulapeter.campfire.chordpro.grid.PlayedTab
import com.pandulapeter.campfire.chordpro.grid.PlayedTune
import com.pandulapeter.campfire.chordpro.grid.SongPlay
import com.pandulapeter.campfire.chordpro.grid.TunePiece
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabPlayback
import com.pandulapeter.campfire.chordpro.tabs.PlayableTab
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.mapper.timeSignatureOf

/**
 * What a song's backing plays that the built-in styles have no say in ([songBackingPlaysOf]): the costly part of its
 * [SongGridBacking], the matching of its sections sung over a grid to their bars above all, so it is built with the song's
 * model, away from the main thread and kept with it, leaving only the styles' names to resolve where the page is drawn
 * ([songGridBackingOf]).
 *
 * @param gridStyles The style each grid's own style line names (null for none), by its environment, in the song's order.
 * @param timeSignatures The meter each grid is in, by its environment: a shown grid's at its own first line, a hidden
 *   one's that of the first section sung over it, since it is heard nowhere else.
 * @param sungTimeSignatures The meter each lyric section sung over a grid plays in, by its directive's ordinal: the one in
 *   force at the section ([SongPlay.time]).
 * @param songStyle The style the song names as its own (`ChordProBacking.styleNameOf`).
 * @param sungStyles The style each lyric section sung over a grid names, with the grid it is sung over, in the order of
 *   their plays.
 * @param styles The song's own styles by their names (`ChordProBacking.stylesByNameIn`), read once for every lookup.
 * @param tabs Every tab of the song as written ([ChordProTabPlayback.tabsOf]), played at its place or not: what its chip
 *   plays and names the style of, and its light finds the moments of. Read for the reader where [areTabsHeard], else
 *   with no tuning known (the song editor's, whose loop plays no tab): their bars and styles, never a note.
 * @param tunes The song's ABC tunes the backing hears (`BackingSource.tunes`), by their environment.
 * @param tuneTexts Each of [tunes] by its text as written (`WrittenTune.text`) and by each piece the page draws it as
 *   ([ChordProTunes.piecesOf]), by which a page's section finds it.
 * @param tunePieces The pieces each of [tunes] is drawn as, by its environment.
 * @param tuneStyles The style each of [tunes] names in its own style line (null for none), by its environment.
 * @param isWhole Whether the backing plays every section of the song ([isEverySectionPlayed]), where song details invites
 *   the reader to its play button.
 */
@Immutable
data class SongBackingPlays(
    val heard: List<SongHeardBar>,
    val timeSignatures: Map<Int, TimeSignature>,
    val sungTimeSignatures: Map<Int, TimeSignature> = emptyMap(),
    val sungLines: SongSungLines,
    val gridStyles: Map<Int, String?>,
    val songStyle: String?,
    val sungStyles: List<SungStyle>,
    val styles: Map<String, BackingStyle>,
    val tabs: List<PlayableTab> = emptyList(),
    val areTabsHeard: Boolean = false,
    val tunes: Map<Int, PlayableTune> = emptyMap(),
    val tuneTexts: Map<String, TuneText> = emptyMap(),
    val tunePieces: Map<Int, List<TunePiece>> = emptyMap(),
    val tuneStyles: Map<Int, String?> = emptyMap(),
    val isWhole: Boolean = false,
) {

    /** The tune a drawn text is of, by its [environment], and where in the tune's whole text it starts ([at]). */
    @Immutable
    data class TuneText(val environment: Int, val at: Int)

    /**
     * The style [styleName] a lyric section sung over a grid, a tab ([isTab]), or a tune ([isTune]) names (null for none;
     * over a tab the tab's own where the section names none), its directive being [sung], and the [environment] of what
     * it is sung over.
     */
    @Immutable
    data class SungStyle(val sung: Int, val environment: Int, val styleName: String?, val isTab: Boolean = false, val isTune: Boolean = false)
}

/**
 * The part of the backing of [song] (the parsed [text], its grids as written) the built-in styles have no say in, or null
 * where nothing but drums sounds in any of its plays and no tab of it sounds alone, which then has nothing to play. A
 * song whose only tab its file leaves out of the order still has one, [SongBackingPlays.heard] empty, so that its chip
 * loops the tab alone. Its tabs are read for [tabs], the reader the loop is handed (`BackingSource.tabs`), and its tunes
 * are [tunes] (`BackingSource.tunes`), so that its bars are the loop's; null plays no tab.
 */
fun songBackingPlaysOf(song: ChordProSong, text: String, tabs: TabPlayer?, tunes: Map<Int, PlayableTune> = emptyMap()): SongBackingPlays? {
    // A page's song has its tabs moved to the reader's strings, which may widen a column and so read a bar's moments
    // otherwise: a tab is read as its file writes it, as the loop reads it, the text parsed again only where it holds one.
    val hasTab = song.blocks.any { block -> block is ChordProBlock.Section && block.lines.any { it is ChordProLine.Tab } }
    val read = if (tabs != null && hasTab) ChordProParser.parse(text) else song
    val plays = ChordProPlays.playsOf(read, tabs, tunes)
    val songTabs = if (hasTab) ChordProTabPlayback.tabsOf(read, tabs ?: UNTUNED_READER) else emptyList()
    if (plays.none { it.isHeard() } && (tabs == null || songTabs.none { it.hasReadableBar })) return null
    val grids = ChordProGrids.gridsOf(read)
    val sectionStyles = ChordProGridSections.stylesOf(text)
    // The tunes are numbered over the text the tunes were performed from, whatever model the page hands in with it.
    val written = if (tunes.isEmpty()) null else if (read !== song) read else ChordProParser.parse(text)
    val timesSung = mutableMapOf<Int, Int>()
    val sungGrids = plays.filter { it.sung != null && it.source is PlayedGrid }
    val firstSungTimes = sungGrids.asReversed().associate { it.source.environment to it.time }
    return SongBackingPlays(
        heard = plays.asSequence().flatMap { play ->
            val occurrence = play.sung?.let { sung -> timesSung.getOrElse(sung) { 0 }.also { timesSung[sung] = it + 1 } } ?: 0
            play.bars.mapIndexed { index, bar ->
                SongHeardBar(play.source.environment, bar.line, bar.bar, sung = play.sung, index = index, occurrence = occurrence, isTab = play.source is PlayedTab, isTune = play.source is PlayedTune, opens = play.opens)
            }
        }.take(MAX_LOOP_BARS).toList(),
        timeSignatures = grids.associate { grid ->
            val time = if (grid.isHidden && grid.environment in firstSungTimes) firstSungTimes[grid.environment] else grid.time
            grid.environment to (timeSignatureOf(time) ?: TimeSignature.COMMON_TIME)
        },
        sungTimeSignatures = sungGrids.asReversed().mapNotNull { play -> play.sung?.let { it to (timeSignatureOf(play.time) ?: TimeSignature.COMMON_TIME) } }.toMap(),
        sungLines = SongSungLines.of(read, plays),
        gridStyles = grids.associate { grid -> grid.environment to sectionStyles.getOrNull(grid.environment) },
        songStyle = ChordProBacking.styleNameOf(read),
        sungStyles = plays.mapNotNull { play -> play.sung?.let { SongBackingPlays.SungStyle(it, play.source.environment, play.styleName, play.source is PlayedTab, play.source is PlayedTune) } },
        styles = ChordProBacking.stylesByNameIn(text),
        tabs = songTabs,
        areTabsHeard = tabs != null,
        tunes = tunes,
        tuneTexts = written?.let { tuneTextsOf(it, tunes.keys) }.orEmpty(),
        tunePieces = written?.let(ChordProTunes::piecesOf)?.withIndex()?.filter { it.index in tunes }?.associate { it.index to it.value }.orEmpty(),
        tuneStyles = if (tunes.isEmpty()) emptyMap() else ChordProTunes.stylesOf(text).withIndex().filter { it.index in tunes }.associate { it.index to it.value },
        isWhole = isEverySectionPlayed(read, plays, tabs?.selectors),
    )
}

/**
 * Whether [plays] reach every section of [song] that holds a line its reader sees: sung over what one of them plays, or
 * holding a grid, a tab, or a tune one of them plays where it is written. The rest of a section cut in two goes with its
 * first piece, and a recalled chorus with the chorus it repeats. A section holding only hidden grids, or only tabs and
 * tunes written for other instruments than the one [selectors] name, is no part of the song read, so it asks for nothing:
 * the backing is parsed from the whole file, every instrument's tabs in it, and a grid hidden is heard under the sections
 * sung over it.
 */
internal fun isEverySectionPlayed(song: ChordProSong, plays: List<SongPlay>, selectors: List<String>?): Boolean {
    val sung = plays.mapNotNullTo(mutableSetOf()) { it.sung }
    val atPlace = plays.filter { it.sung == null }
    val grids = atPlace.filter { it.source is PlayedGrid }.mapTo(mutableSetOf()) { it.source.environment }
    val tabs = atPlace.filter { it.source is PlayedTab }.mapTo(mutableSetOf()) { it.source.environment }
    val tunes = atPlace.filter { it.source is PlayedTune }.mapTo(mutableSetOf()) { it.source.environment }
    return song.blocks.all { block ->
        block !is ChordProBlock.Section || block.isContinuation || block.lines.none { it.isShownTo(selectors) } ||
            block.sungOver?.ordinal in sung ||
            block.lines.any { line ->
                when (line) {
                    is ChordProLine.Grid -> line.environment in grids
                    is ChordProLine.Tab -> line.environment in tabs
                    is ChordProLine.Verbatim -> line.tune in tunes
                    else -> false
                }
            }
    }
}

/** Whether the reader of the instrument [selectors] name (any, where null) sees this line in the song. */
private fun ChordProLine.isShownTo(selectors: List<String>?) = when (this) {
    is ChordProLine.Lyrics -> true
    is ChordProLine.Grid -> !isHidden
    is ChordProLine.Tab -> selectors == null || ChordProConditionals.holds(selector, selectors)
    is ChordProLine.Verbatim -> selectors == null || ChordProConditionals.holds(selector, selectors)
    ChordProLine.Blank -> false
}

/**
 * The whole text of each tune of [song] the backing hears ([environments]), then each piece it is drawn as, first written
 * first where two are written alike.
 */
private fun tuneTextsOf(song: ChordProSong, environments: Set<Int>): Map<String, SongBackingPlays.TuneText> {
    val heard = ChordProTunes.tunesOf(song).withIndex().filter { it.index in environments }
    val pieces = ChordProTunes.piecesOf(song)
    val texts = heard.map { (environment, tune) -> tune.text.trim() to SongBackingPlays.TuneText(environment, at = 0) } +
        heard.flatMap { (environment, _) -> pieces[environment].map { piece -> piece.text.trim() to SongBackingPlays.TuneText(environment, piece.at) } }
    return texts.asReversed().toMap()
}

/**
 * A reader no tuning is known of, for a song read where no tab is heard (the song editor's): its tabs' bars and styles
 * are read all the same, their notes none, as for a staff nothing settles.
 */
private val UNTUNED_READER = TabPlayer(
    selectors = emptyList(),
    tuning = null,
    hidesTabs = false,
    assumedTuning = { _, _ -> null },
    stringName = { "" },
    notation = ChordNotation.STANDARD,
)
