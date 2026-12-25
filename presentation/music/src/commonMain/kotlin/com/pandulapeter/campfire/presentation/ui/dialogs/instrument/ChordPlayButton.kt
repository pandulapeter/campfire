/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.instrument

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.model.ChordVoicing
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_chord_play
import com.pandulapeter.campfire.presentation.ui.phrase.PhrasePlayButton
import com.pandulapeter.campfire.presentation.ui.phrase.PhrasePlayer

/**
 * A chord sheet's header button playing [shape], the one the songs draw the chord with (the one marked in the grid), as
 * it sounds: on [tuning]'s strings above [capo], string by string and then together ([PhrasePlayer.toggleChord]). The
 * chord sounds only while its sheet can be seen, so the app going out of sight stops it, as it does a scale.
 */
@Composable
internal fun ChordPlayButton(
    phrasePlayer: PhrasePlayer,
    shape: ChordVoicing,
    tuning: ChordTuning,
    capo: Int,
) {
    val isPlaying by phrasePlayer.isChordPlaying.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { phrasePlayer.stop() }
    PhrasePlayButton(
        // The header leaves an action as little room at the end as an icon button's glyph needs inside its own; a filled
        // circle is drawn to its bounds, so it keeps the rest itself, ending as far from the edge as the close glyph starts.
        modifier = Modifier.padding(start = 8.dp, end = 12.dp),
        isPlaying = isPlaying,
        label = stringResource(Res.string.song_details_chord_play),
        onTogglePlaying = { phrasePlayer.toggleChord(shape, tuning, capo) },
    )
}
