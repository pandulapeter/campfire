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
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingPlays
import com.pandulapeter.campfire.presentation.ui.backing.SongHeardBar
import com.pandulapeter.campfire.presentation.ui.songView.GridBacking
import com.pandulapeter.campfire.presentation.ui.songView.LocalTuneNotesHeard
import com.pandulapeter.campfire.presentation.ui.songView.TuneBeatHeard

/**
 * What [LocalTuneNotesHeard] gives the song's tunes as its backing heard them ([tunes], by their environment, and
 * [tuneTexts], by which a drawn tune finds its own: `SongBackingPlays.tunes` and `tuneTexts`): the beat of the bar
 * [backing] hears, where that bar is the tune's, at its place or under a lyric section sung over it, never while a tab
 * loops alone. Null where nothing plays the song.
 */
@Composable
fun rememberTuneNotesHeard(
    backing: GridBacking?,
    tunes: Map<Int, PlayableTune>,
    tuneTexts: Map<String, SongBackingPlays.TuneText>,
): ((tune: String) -> TuneBeatHeard?)? =
    remember(backing, tunes, tuneTexts) {
        if (backing == null || tunes.isEmpty()) return@remember null
        val heard: (String) -> TuneBeatHeard? = heard@{ tune ->
            val beat = backing.heardBeat() ?: return@heard null
            val bar = backing.heardTuneBar() ?: return@heard null
            val written = tuneTexts[tune.trim()] ?: return@heard null
            val played = tunes[written.environment]?.takeIf { bar.environment == written.environment } ?: return@heard null
            // The notes are counted in the tune's whole text, the drawn piece starting [SongBackingPlays.TuneText.at] into it.
            TuneBeatHeard(tune = played, bar = bar.bar, pieceStart = written.at, length = tune.length, beat = beat, isHeld = backing.isHeld())
        }
        heard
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
