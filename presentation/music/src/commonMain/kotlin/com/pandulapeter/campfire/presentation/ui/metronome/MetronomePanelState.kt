/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import com.pandulapeter.campfire.presentation.ui.navigation.LocalScreenPlayback

/**
 * What [com.pandulapeter.campfire.presentation.ui.metronome.MetronomePanel] shows, for the two screens that have one.
 *
 * @param timeSignature The bar the click counts, which the accents tapped on the panel are stored under: the song's own on
 *   a song, the signature's on the Metronome tab.
 * @param isPlaying Whether the engine counts, which the beats light with: a backing played without its clicks counts too.
 * @param isClickSounding Whether clicks are heard, which a play button shows as its stop: under a backing played without
 *   them, pressing it brings the clicks in ([MetronomeController.toggleMetronome]), so it offers play.
 */
@Immutable
data class MetronomePanelState(
    val timeSignature: TimeSignature,
    val beatLevels: List<BeatLevel>,
    val isPlaying: Boolean,
    val isClickSounding: Boolean,
    val isFlashEnabled: Boolean,
)

/**
 * The [MetronomePanelState] of [metronomeController], collected in the composition rather than read off the view model's flows'
 * current values, so that a `{time}` saved or synced while the panel is up redraws the bar, and in the same frame as the
 * pager's page change that makes another song the click's. A playing click draws the bar that is heard instead: the
 * song paged to waits for the end of the bar, and only then does the row take its signature. While a change to another
 * signature waits, the accents drawn are the heard bar's own too, since the click finishes it with them. While a back gesture that would stop the click is dragged, it is shown stopped
 * already (`ScreenPlayback.isStopPreviewed`).
 */
@Composable
fun rememberMetronomePanelState(
    metronomeController: MetronomeController,
    libraryState: LibraryState,
    songTextStore: SongTextStore,
): MetronomePanelState {
    val playback by metronomeController.metronomePlayback.collectAsStateWithLifecycle()
    val settings by metronomeController.metronomeSettings.collectAsStateWithLifecycle()
    val songsByFileName by libraryState.songsByFileName.collectAsStateWithLifecycle()
    val songsBeingRenamed by songTextStore.songsBeingRenamed.collectAsStateWithLifecycle()
    val songBeatLevels by metronomeController.songBeatLevels.collectAsStateWithLifecycle()
    val context = metronomeController.metronomeContext
    val timeSignature = (playback as? MetronomePlayback.Playing)?.pattern?.timeSignature
        ?: metronomeTimeSignatureOf(context, settings) { songsByFileName[it] ?: songsBeingRenamed[it] }
    val barBeingLeft = playback.barBeingLeft
    val isStopPreviewed = LocalScreenPlayback.current.isStopPreviewed
    return MetronomePanelState(
        timeSignature = timeSignature,
        beatLevels = barBeingLeft?.let { pattern -> List(pattern.timeSignature.beats) { index -> pattern.beatLevel(index) } }
            ?: settings.beatLevelsOf(timeSignature, songBeatLevels = (context as? MetronomeContext.Song)?.let { songBeatLevels[it.songFileName] }),
        isPlaying = playback is MetronomePlayback.Playing && !isStopPreviewed,
        isClickSounding = (playback as? MetronomePlayback.Playing)?.pattern?.isClickSounding == true && !isStopPreviewed,
        isFlashEnabled = settings.isVisualBeatEnabled,
    )
}
