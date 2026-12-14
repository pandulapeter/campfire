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
import com.pandulapeter.campfire.presentation.ui.songView.BackingHeardLine
import com.pandulapeter.campfire.presentation.ui.songView.GridBacking

/**
 * The tune's bar [backing] hears at the tune's own place, as the page follows it ([BackingHeardLine.Tune]: the tune's
 * text and where it writes the bar's notes), null while it hears none there; a lyric section sung over a tune is followed
 * by its sung line instead, as over a grid. Null where nothing plays the song's tunes. Reads state.
 */
@Composable
fun rememberTuneHeard(backing: GridBacking?, plays: SongBackingPlays?): (() -> BackingHeardLine.Tune?)? =
    remember(backing, plays) {
        if (backing == null || plays == null || plays.tunes.isEmpty()) return@remember null
        // Two tunes written alike are one text, the first written's (`tuneTexts`).
        val texts = plays.tuneTexts.entries.associate { (text, environment) -> environment to text }
        val barNotes = plays.tunes.mapValues { (_, tune) -> tune.notes.groupBy { it.bar }.mapValues { (_, notes) -> notes.mapTo(mutableSetOf()) { it.offset } } }
        val heard: () -> BackingHeardLine.Tune? = heard@{
            val bar = backing.heardTuneBar()?.takeIf { it.sung == null } ?: return@heard null
            val text = texts[bar.environment] ?: return@heard null
            BackingHeardLine.Tune(tune = text, notes = barNotes[bar.environment]?.get(bar.bar).orEmpty())
        }
        heard
    }
