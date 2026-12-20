/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.chordpro.model.SungOver
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabPlayback
import com.pandulapeter.campfire.chordpro.tabs.PlayableTab

/**
 * One grid or tab played at one place of a song ([ChordProPlays.playsOf]): a grid or a played tab at its own place, or the
 * grid a lyric section is sung over, at the section's.
 *
 * @param source What plays: a grid or a tab, which names the play with [sung] (its kind, its environment), so a grid
 *   played twice lights only where it is heard.
 * @param sung The [com.pandulapeter.campfire.chordpro.model.SungOver.ordinal] of the section sung over the grid or the
 *   tab, or null for a grid or a tab played where it is written.
 * @param styleName The style the sung section's style line names, a tab's own style line's ([PlayableTab.style]: under a
 *   section sung over the tab where the section names none), or null where it names none or a grid plays at its place.
 * @param times How many passes of the grid ([PlayableGrid.pass]) play here in a row ([GridFinder.timesOf]), or of a
 *   tab sung over, each a time through its heard bars; 1 for a grid or a tab at its place, which plays as written, every
 *   pass of it.
 * @param tempo The `{tempo}` in force where the play is heard, as the file writes it, null where the song names none: the
 *   source's own ([PlaySource.tempo]) at its place, the one in force at a sung section's.
 * @param time The `{time}` in force where the play is heard, as [tempo] is: the source's own ([PlaySource.time]) at its
 *   place, and for a grid sung over the one in force at the sung section's, a grid's bars lasting a bar of whatever meter
 *   they are heard in; a tab or a tune sung over keeps its own, its notes having lengths of their own.
 * @param keyChanges The semitones each of [bars] is heard moved by from how the file writes it (a tune's, from how it
 *   was performed), for a section of a song whose key changes (`{transpose}`), so that it is played in the key its words
 *   are drawn in, whatever key the bar is heard in at its source's own place; empty where the song's never changes, and at
 *   that place. The bars are not moved by it: [inKeyHeard] moves them.
 * @param opens For a grid, a tab, or a tune played at its place above the words of a section sung over a grid, a tab, or
 *   a tune, that section's [com.pandulapeter.campfire.chordpro.model.SungOver.ordinal], so that the section played from
 *   its start plays it first, as it is read; null for any other play.
 */
public data class SongPlay(
    val source: PlaySource,
    val sung: Int?,
    val styleName: String?,
    val times: Int = 1,
    val tempo: String? = source.tempo,
    val time: String? = source.time,
    val keyChanges: List<Int> = emptyList(),
    val opens: Int? = null,
) {

    /**
     * The bars the play holds, in the order they are heard: at its place a grid's heard bars [times] times, sung over it
     * [times] of its passes, at most a grid's most heard bars; a tab's heard bars' chords
     * ([com.pandulapeter.campfire.chordpro.tabs.TabPlayedBar.chords]), [times] times through, its notes beside them in
     * [PlayedTab.tab]. What every
     * consumer reads, so that a bar's index here is the one a section's chords are matched by.
     */
    public val bars: List<GridPlayedBar> = when (source) {
        is PlayedGrid -> if (sung == null) source.grid.barsPlayed(times) else source.grid.passesPlayed(times)
        is PlayedTab -> ChordProPlays.tabBarsPlayed(source.tab, times)
        is PlayedTune -> List(times.coerceAtLeast(1)) { source.tune.bars }.flatten()
    }

    /** The grid played, or null where the play is a tab's. */
    public val grid: PlayableGrid? get() = (source as? PlayedGrid)?.grid

    /**
     * This play of a song as written with its [keyChanges] made in what it plays, chords and notes alike, its source then
     * holding every bar of it once, since one time through a grid may be in another key than the next. Its chords are
     * moved by [semitones] too, as [com.pandulapeter.campfire.chordpro.chords.ChordProTransposer] moves a song's for the
     * shapes it is played with; its notes are moved by whoever plays them.
     */
    public fun inKeyHeard(semitones: Int): SongPlay {
        if (keyChanges.isEmpty()) return this
        val moved = bars.mapIndexed { index, bar -> bar.withChordsMovedBy(semitones + keyChanges[index]) }
        val source = when (source) {
            is PlayedGrid -> PlayedGrid(source.grid.copy(bars = moved, pass = moved))
            is PlayedTab -> source.tab.let { tab ->
                PlayedTab(
                    tab.copy(
                        bars = moved.mapIndexed { index, chords ->
                            tab.bars[index % tab.bars.size].copy(chords = chords, keyChange = keyChanges[index])
                        },
                    ),
                )
            }
            is PlayedTune -> source.tune.let { tune ->
                val notesOfBar = tune.notes.groupBy { it.bar }
                PlayedTune(
                    tune.copy(
                        bars = moved,
                        notes = moved.indices.flatMap { index ->
                            notesOfBar[index % tune.bars.size].orEmpty().map { it.copy(bar = index, midiNote = it.midiNote + keyChanges[index]) }
                        },
                    ),
                )
            }
        }
        return copy(source = source, times = 1, keyChanges = emptyList())
    }
}

/** The one order a song's grids, tabs, and tunes are heard in, which the backing's loop, the song's screen, and the chord lane all read. */
public object ChordProPlays {

    /**
     * Every play of [song] in the order of its blocks: each grid that is not hidden at the place of its first line (as
     * [ChordProGrids.gridsOf] orders them), and each section sung over a grid ([ChordProBlock.Section.sungOver]) that grid
     * again at the section's place, a recalled chorus sung over one playing it once more. A name no grid answers to
     * ([GridFinder.of]) plays nothing. Each grid keeps the tempo and the time in force at its own first line; a sung section
     * plays at the tempo in force at its own place ([SongPlay.tempo]), over a grid in the time in force there too
     * ([SongPlay.time]), in the key of its words ([SongPlay.keyChanges]).
     *
     * A tab plays at the place of its first line unless its file leaves it out ([PlayableTab.isPlayed]), read for
     * [player] ([ChordProTabPlayback.tabsOf]), where it can: one of its bars sounds ([PlayableTab.hasReadableBar]), so a
     * sketch or a run no tuning settles takes no time in the order; only one whose selector holds for [player]
     * ([ChordProConditionals.holds]), the rule [ChordProConditionals.resolved] leaves the others out of the reader's text
     * by, so a song parsed as written plays what its reader sees. No tab plays without a [player]: a caller asking about
     * the grids alone (a writer, the chord lane) passes none, and every caller whose plays are matched to another's must
     * pass the same.
     *
     * A section whose directive names no grid plays a tab of that name ([GridFinder.tabsNamed]), played at its place or
     * not, one its selector holds for, its notes under the lyrics as many times through as its chords take
     * ([tabTimesOf]), in the section's style, else the tab's own, else none; read only for a [player] too.
     *
     * An ABC tune plays at its place where [tunes] holds it, by its [PlayableTune.environment] ([ChordProTunes.tunesOf]):
     * the caller hears it, and leaves out a tune it cannot play or does not show. It plays at the `{tempo}` in force
     * there, its own only where none is. A section whose directive names neither a grid nor a tab plays a tune of that
     * name ([GridFinder.tunesNamed]), its melody and chords under the lyrics as many times through as its chords take
     * ([tuneTimesOf]), in the section's style, else the tune's own ([ChordProTunes.stylesOf], which the caller resolves as
     * it resolves a grid's), else the song's. Every caller whose plays are matched to another's must pass the same [tunes].
     */
    public fun playsOf(song: ChordProSong, player: TabPlayer?, tunes: Map<Int, PlayableTune> = emptyMap()): List<SongPlay> {
        val finder = GridFinder(song)
        val tabs = player?.let { playedTabsOf(song, it) }.orEmpty()
        val sungTabs = player?.takeIf { finder.tabNames.isNotEmpty() }?.let { reader -> lazy { shownTabsOf(song, reader) } }
        if (finder.grids.isEmpty() && tabs.isEmpty() && sungTabs == null && tunes.isEmpty()) return emptyList()
        val sungLines = sungLinesOf(song)
        val plays = mutableListOf<SongPlay>()
        val seen = mutableSetOf<Int>()
        val seenTabs = mutableSetOf<Int>()
        var tempo = song.metadata.tempo
        var time = song.metadata.time
        val seenTunes = mutableSetOf<Int>()
        val blockKeys = song.blockKeys()
        val keys = SungKeys.of(song, blockKeys)
        fun addSung(play: SongPlay, lines: List<ChordProLine>, recalledIn: Int?) {
            plays += if (keys == null) play else play.copy(keyChanges = keys.changesOf(play, lines, recalledIn))
        }
        fun sung(section: ChordProBlock.Section?, recalledIn: Int? = null) {
            val sungOver = section?.sungOver ?: return
            val lines = sungLines[sungOver.ordinal].orEmpty()
            val grid = finder.of(sungOver)
            if (grid != null) {
                addSung(SongPlay(PlayedGrid(grid), sung = sungOver.ordinal, styleName = sungOver.styleName, times = finder.timesOf(sungOver, grid, lines), tempo = tempo, time = time), lines, recalledIn)
                return
            }
            if (sungOver.isImplicit) return
            val tab = sungTabs?.value?.let { shown -> finder.tabsNamed(sungOver.name).firstNotNullOfOrNull(shown::get) }
            if (tab != null) {
                val times = sungOver.times ?: tabTimesOf(tab, lines) ?: 1
                addSung(SongPlay(PlayedTab(tab), sung = sungOver.ordinal, styleName = sungOver.styleName ?: tab.style, times = times, tempo = tempo), lines, recalledIn)
                return
            }
            val tune = finder.tunesNamed(sungOver.name).firstNotNullOfOrNull(tunes::get) ?: return
            val times = sungOver.times ?: tuneTimesOf(tune, lines) ?: 1
            addSung(SongPlay(PlayedTune(tune), sung = sungOver.ordinal, styleName = sungOver.styleName, times = times, tempo = tempo ?: tune.tempo), lines, recalledIn)
        }
        // A recalled chorus draws the grids it holds again, but they are heard once, where they are written.
        song.blocks.forEachIndexed { index, block ->
            when (block) {
                is ChordProBlock.Section -> {
                    // A tune's own section plays its tune alone; one holding a tune among its lines is sung as any other,
                    // from its first line of words, so that a tab or a tune written above them plays first, where it is
                    // read. One between two lines of words still plays after the whole sung play, which is one.
                    var isSungPending = !block.isContinuation && !block.isTuneOwn
                    block.lines.forEach { line ->
                        if (isSungPending && line is ChordProLine.Lyrics) {
                            isSungPending = false
                            sung(block)
                        }
                        val opens = block.sungOver?.ordinal?.takeIf { isSungPending }
                        if (line is ChordProLine.Grid && seen.add(line.environment)) {
                            finder.byEnvironment[line.environment]?.takeUnless { it.isHidden }?.let { plays += SongPlay(PlayedGrid(it), sung = null, styleName = null, opens = opens) }
                        }
                        if (line is ChordProLine.Tab && seenTabs.add(line.environment)) {
                            tabs[line.environment]?.let { plays += SongPlay(PlayedTab(it), sung = null, styleName = it.style, opens = opens) }
                        }
                        val written = (line as? ChordProLine.Verbatim)?.tune
                        if (written != null && seenTunes.add(written)) {
                            tunes[written]?.let { tune -> plays += SongPlay(PlayedTune(tune), sung = null, styleName = null, tempo = tempo ?: tune.tempo, opens = opens) }
                        }
                    }
                    if (isSungPending) sung(block)
                }
                is ChordProBlock.ChorusRecall -> sung(block.blocks.firstOrNull { it is ChordProBlock.Section } as ChordProBlock.Section?, recalledIn = blockKeys[index])
                is ChordProBlock.Timing -> {
                    tempo = block.tempo
                    time = block.time
                }
                else -> Unit
            }
        }
        return plays
    }

    /**
     * Whether [plays] reach every section of [song] that holds a line its reader sees: sung over what one of them plays, or
     * holding a grid, a tab, or a tune one of them plays where it is written. The rest of a section cut in two goes with its
     * first piece, and a recalled chorus with the chorus it repeats. A section holding only hidden grids, or only tabs and
     * tunes written for other instruments than the one [selectors] name, is no part of the song read, so it asks for nothing:
     * the backing is parsed from the whole file, every instrument's tabs in it, and a grid hidden is heard under the sections
     * sung over it. A lyric section does not say whom it is written for (`{start_of_verse-ukulele}`), so one standing in
     * [song] is asked for whoever reads it: a caller asking for one reader parses the text they read
     * ([ChordProConditionals.resolved]).
     */
    public fun isEverySectionPlayed(song: ChordProSong, plays: List<SongPlay>, selectors: List<String>?): Boolean {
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

    /** The tabs of [song] played at their places that [player] is shown, by their environments. */
    private fun playedTabsOf(song: ChordProSong, player: TabPlayer): Map<Int, PlayableTab> {
        if (song.blocks.none { block -> block is ChordProBlock.Section && block.lines.any { it is ChordProLine.Tab && it.isPlayed } }) return emptyMap()
        return shownTabsOf(song, player).filterValues { it.isPlayed && it.hasReadableBar }
    }

    /** Every tab of [song] that [player] is shown, by their environments. */
    private fun shownTabsOf(song: ChordProSong, player: TabPlayer): Map<Int, PlayableTab> =
        ChordProTabPlayback.tabsOf(song, player).filter { ChordProConditionals.holds(it.selector, player.selectors) }.associateBy { it.environment }

    /**
     * The fewest times through [tab], 1 to [MatchingGrid.MAX_TIMES], whose chords ([tabBarsPlayed]) the chords of [lines]
     * match, or null: what a section sung over a tab writing no `times` plays, as over a grid ([GridFinder.timesOf]).
     */
    internal fun tabTimesOf(tab: PlayableTab, lines: List<ChordProLine>): Int? =
        (1..MatchingGrid.MAX_TIMES).firstOrNull { ChordProSungBars.matches(lines, tabBarsPlayed(tab, it)) }

    /**
     * The fewest times through [tune], 1 to [MatchingGrid.MAX_TIMES], whose bars the chords of [lines] match, or null: what
     * a section sung over a tune writing no `times` plays, as over a grid ([GridFinder.timesOf]).
     */
    internal fun tuneTimesOf(tune: PlayableTune, lines: List<ChordProLine>): Int? =
        (1..MatchingGrid.MAX_TIMES).firstOrNull { times -> ChordProSungBars.matches(lines, List(times) { tune.bars }.flatten()) }

    /** The chords of [tab]'s heard bars, [times] times through: what a play of it holds ([SongPlay.bars]). */
    internal fun tabBarsPlayed(tab: PlayableTab, times: Int): List<GridPlayedBar> {
        val once = tab.bars.map { it.chords }
        return List(times.coerceAtLeast(1)) { once }.flatten()
    }

    /** The lines of every section of [song] sung over a grid, every piece in order, by its [SungOver.ordinal]. */
    private fun sungLinesOf(song: ChordProSong): Map<Int, List<ChordProLine>> = song.blocks.filterIsInstance<ChordProBlock.Section>()
        .mapNotNull { section -> section.sungOver?.let { it.ordinal to section.lines } }
        .groupBy({ it.first }, { it.second })
        .mapValues { it.value.flatten() }

    /** The name of a section of [type] by its kind (`{start_of_intro}` is `intro`), or null for an unnamed paragraph. */
    internal fun kindNameOf(type: SectionType) = when (type) {
        SectionType.Verse -> "verse"
        SectionType.Chorus -> "chorus"
        SectionType.Bridge -> "bridge"
        is SectionType.Custom -> type.name
        SectionType.Paragraph -> null
    }
}
