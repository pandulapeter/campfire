/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songBacking

import androidx.compose.runtime.State
import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.backing.BackingLoop
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingPause
import com.pandulapeter.campfire.presentation.ui.backing.SongGridBacking
import com.pandulapeter.campfire.presentation.ui.backing.SungHeard
import com.pandulapeter.campfire.presentation.ui.backing.beatFractionOf
import com.pandulapeter.campfire.presentation.ui.songView.BackingHearing
import com.pandulapeter.campfire.presentation.ui.songView.tabHeardOf

/**
 * What the page of the song [fileName] hears of its backing [grids] ([BackingHearing]): the [playing] song's [beat], its
 * bar the song's where the [loop] counts bars of its own, or, while the light is [held] for this song (paused, or
 * counting in its resume), the first beat of the bar it comes in at, held still, so that the page keeps what was played
 * dimmed and that bar lit. [tabAlone] is the tab looping alone, whose loop counts bars of its own.
 */
internal class SongPageHearing(
    private val fileName: String,
    private val grids: SongGridBacking,
    private val playing: State<String?>,
    private val beat: State<MetronomeBeat?>,
    private val loop: State<BackingLoop?>,
    private val tabAlone: State<Int?>,
    private val held: State<SongBackingPause?>,
) : BackingHearing {

    fun isThisSong() = playing.value == fileName

    /** The beat this song's backing plays, held or not, its bar the song's. */
    fun playedBeat(): MetronomeBeat? = beat.value?.takeIf { isThisSong() }?.let { beat ->
        beat.copy(accompanimentBar = beat.accompanimentBar?.let { loop.value?.songBarOf(it) ?: it })
    }

    /** The bar of the song this song's backing plays, never one held: what its chips show playing. */
    fun playedBar() = playedBeat()?.accompanimentBar?.let { grids.heardAt(it, tabAlone.value) }

    override fun heardBeat() = heldBeatOf(held.value, fileName) ?: playedBeat()

    override fun isHeld() = held.value?.fileName == fileName

    private fun heardBar() = heardBeat()?.accompanimentBar?.let { grids.heardAt(it, tabAlone.value) }

    // A grid lights only where it is heard at its own place, never while a lyric section is sung over it.
    override fun litBar() = heardBar()?.takeIf { it.isGridAtPlace }

    override fun heardSung(): SungHeard? {
        val beat = heardBeat() ?: return null
        val bar = heardBar() ?: return null
        // Read in the loop's own bar, which knows how long it lasts; a held beat is its bar's first, whatever the bar.
        val loopBar = this.beat.value?.takeIf { heldBeatOf(held.value, fileName) == null && isThisSong() }?.accompanimentBar
        return grids.sungHeardAt(bar, fraction = loop.value.beatFractionOf(loopBar, beat), tabAlone = tabAlone.value)
    }

    override fun heardTab() = heardBar()?.let { bar -> tabHeardOf(bar, grids.tabs[bar.environment], isAlone = tabAlone.value != null) }
}

/**
 * The beat the page of the song [fileName] is held at while [held] is this song's: the first of the bar it comes in at,
 * so that the page shows that bar lit as its first moment, which is where the backing comes back in.
 */
internal fun heldBeatOf(held: SongBackingPause?, fileName: String): MetronomeBeat? = held?.takeIf { it.fileName == fileName }?.let {
    MetronomeBeat(beatIndex = 0, barIndex = 0, level = BeatLevel.ACCENT, isSubdivision = false, accompanimentBar = it.bar)
}
