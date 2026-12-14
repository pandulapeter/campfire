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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingPlays
import com.pandulapeter.campfire.presentation.ui.backing.SongHeardBar
import com.pandulapeter.campfire.presentation.ui.backing.tuneNotesHeardAt
import com.pandulapeter.campfire.presentation.ui.songView.GridBacking
import com.pandulapeter.campfire.presentation.ui.songView.LocalTuneNotesHeard

/**
 * What [LocalTuneNotesHeard] gives the song's tunes ([SongBackingPlays.tunes]): the notes of the bar [backing] hears,
 * where that bar is the tune's, at its place or under a lyric section sung over it, never while a tab loops alone.
 * Null where nothing plays the song.
 */
@Composable
fun rememberTuneNotesHeard(backing: GridBacking?, plays: SongBackingPlays?): ((tune: String) -> Set<Int>)? =
    remember(backing, plays) {
        if (backing == null || plays == null || plays.tunes.isEmpty()) return@remember null
        val notesOf: (String) -> Set<Int> = notes@{ tune ->
            val beat = backing.heardBeat() ?: return@notes emptySet()
            val bar = backing.heardTuneBar() ?: return@notes emptySet()
            val environment = plays.tuneTexts[tune.trim()]
            val played = plays.tunes[environment]?.takeIf { bar.environment == environment } ?: return@notes emptySet()
            tuneNotesHeardAt(played, bar.bar, beat.beatIndex, beat.timeSignature.beats)
        }
        notesOf
    }

/**
 * The bar of an ABC tune this backing hears, at the tune's place or under a lyric section sung over it, null while it
 * hears none, and while a tab loops alone, whose loop counts bars of its own. Reads state.
 */
internal fun GridBacking.heardTuneBar(): SongHeardBar? {
    val loopBar = heardBeat()?.accompanimentBar ?: return null
    val bars = heardBars.takeIf { it.isNotEmpty() && heardTab() == null } ?: return null
    return bars[loopBar.mod(bars.size)].takeIf { it.isTune }
}
