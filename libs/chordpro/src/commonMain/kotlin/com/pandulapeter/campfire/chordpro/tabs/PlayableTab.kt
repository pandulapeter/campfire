/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.tabs

import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.TabTuning

/**
 * One `{start_of_tab}` … `{end_of_tab}` environment of a song as one tab to play, see [ChordProTabPlayback].
 *
 * @property environment Which `{start_of_tab}` of the song this is, counted from 0: [ChordProLine.Tab.environment].
 * @property label The label of the environment (`{start_of_tab: Riff}`), or null.
 * @property selector The instrument its selector names (`{start_of_tab-bass}`), with a `!` where negated, or null.
 * @property tuning The strings its first system is written for, as the tab is heard (its own instrument, never the
 *   reader's): [TabTuning.instrument] names the voice it is played on. Null where nothing settles them; each bar carries
 *   its own system's ([TabPlayedBar.tuning]).
 * @property isPlayed Whether it plays at its place in the song where it can
 *   ([com.pandulapeter.campfire.chordpro.grid.ChordProPlays.playsOf]): true unless `{x_campfire_tab: play="false"}` leaves it out, a demonstration then, played only alone.
 * @property style The style its own style line names (as a writer writes a name), or null: the band under it is then none.
 * @property tempo The `{tempo}` and [time] in force at its first line, as the file writes them, null where the song names
 *   none: it plays in one of each, as a grid does.
 * @property writtenBars Every bar once, in the order written: what the editor marks an unreadable bar by.
 * @property bars The bars in the order they are heard: a system followed by `x3` three times, a `|:` … `:|` pair inside
 *   a system twice, at most a grid's most heard bars. Never empty.
 * @property plainRepeats The repeat signs read as plain bar lines, where they stand: a `|:` or `:|` without its pair in
 *   its system, and a volta's number over a staff (`1.`, `2.`), whose endings are all played in turn.
 */
public data class PlayableTab(
    val environment: Int,
    val label: String?,
    val selector: String?,
    val tuning: TabTuning?,
    val isPlayed: Boolean,
    val style: String?,
    val tempo: String?,
    val time: String?,
    val writtenBars: List<TabPlayedBar>,
    val bars: List<TabPlayedBar>,
    val plainRepeats: List<TabPlace> = emptyList(),
) {

    /**
     * Whether any bar both has its columns say when its notes play and a tuning saying what they sound: a tab with none
     * sounds nothing and is offered no play.
     */
    val hasReadableBar: Boolean get() = writtenBars.any { it.isReadable && it.tuning != null }

    /**
     * This tab with the chords of its heard [bars] moved by [semitones] and each bar's own [TabPlayedBar.keyChange], as
     * [ChordProTransposer] moves a song's; its notes are moved by whoever plays them. Moving the tab's text instead could
     * widen a column with a fret that gains a digit, and so read the bar's time otherwise than it is written.
     */
    public fun withChordsMovedBy(semitones: Int): PlayableTab = if (bars.all { it.keyChange == -semitones }) {
        this
    } else {
        copy(bars = bars.map { bar -> bar.copy(chords = bar.chords.withChordsMovedBy(semitones + bar.keyChange)) })
    }
}
