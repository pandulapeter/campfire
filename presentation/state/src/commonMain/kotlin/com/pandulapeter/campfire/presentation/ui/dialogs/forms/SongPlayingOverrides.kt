/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.forms

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_capo
import com.pandulapeter.campfire.presentation.resources.song_details_playing_override_transposition
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverrides
import com.pandulapeter.campfire.presentation.ui.playing.effectiveCapo
import com.pandulapeter.campfire.presentation.ui.playing.effectiveTempo
import com.pandulapeter.campfire.presentation.ui.playing.playsWithoutCapo
import com.pandulapeter.campfire.presentation.ui.playing.transpositionLabel
import kotlinx.coroutines.flow.StateFlow

/**
 * How the song is being played differently from its file where it is read, named one value at a time, and what takes
 * all of it back. Read live, so a reset empties it while whatever shows it is open.
 */
@Immutable
internal class SongPlayingOverrides(
    val labels: List<String>,
    val onReset: () -> Unit,
)

/**
 * The overrides of [song] read through [setlistFileName], or in the library where it is null. Only those
 * of the features switched on ([shownPlayingOverrides]): an override nobody is shown is not one to be named or taken
 * back either.
 */
@Composable
internal fun songPlayingOverrides(
    playingOverrides: PlayingOverrides,
    userPreferencesFlow: StateFlow<UserPreferences?>,
    song: Song,
    setlistFileName: String?,
): SongPlayingOverrides {
    val transpositions by playingOverrides.transpositions.collectAsStateWithLifecycle()
    val tempos by playingOverrides.tempos.collectAsStateWithLifecycle()
    val capos by playingOverrides.capos.collectAsStateWithLifecycle()
    val userPreferences by userPreferencesFlow.collectAsStateWithLifecycle()
    val shown = shownPlayingOverrides(
        song = song,
        transposition = transpositions[song.fileName, setlistFileName],
        capo = effectiveCapo(song = song, setlistFileName = setlistFileName, capos = capos),
        tempo = effectiveTempo(song = song, setlistFileName = setlistFileName, tempos = tempos),
        areChordsEnabled = userPreferences?.areChordsEnabled != false,
        isKeyShown = userPreferences?.areChordsEnabled != false || setlistFileName != null,
        isCapoShown = userPreferences?.capoKeepsKey != true || !userPreferences.playsWithoutCapo,
        isMetronomeEnabled = userPreferences?.isMetronomeEnabled != false,
    )
    val labels = listOfNotNull(
        shown.transposition.takeIf { it != 0 }?.let {
            textResource(Res.string.song_details_playing_override_transposition, transpositionLabel(transposition = it, key = null))
        },
        shown.capo?.let { stringResource(Res.string.song_details_capo, it.fret) },
        shown.tempo?.let { stringResource(Res.string.song_details_tempo, it.bpm.toString()) },
    )
    return SongPlayingOverrides(
        labels = labels,
        onReset = {
            if (shown.transposition != 0) playingOverrides.setTransposition(song.fileName, setlistFileName, 0)
            if (shown.capo != null) playingOverrides.resetCapo(song.fileName, setlistFileName)
            if (shown.tempo != null) playingOverrides.resetTempo(song.fileName, setlistFileName)
        },
    )
}
