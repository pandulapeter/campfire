/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_capo_short
import com.pandulapeter.campfire.presentation.resources.song_details_dock_key_short
import com.pandulapeter.campfire.presentation.ui.playing.isCapoShownFor
import com.pandulapeter.campfire.presentation.ui.playing.songPlaybackOf
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.SetlistSlots
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.SongDetailsHolders
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.SongDetailsSteps
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.SongDockState
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.headerKeyOf
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.isKeyShown
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.songPositionText
import com.pandulapeter.campfire.presentation.ui.state.setlists.setlistBreakText

/**
 * [SongFullscreenStrip] for the song of [songs] the pager is on: with the key that sounds wherever the app bar's chip
 * names one ([isKeyShown]) and the capo the chords are played with, and led by its place where it is read from a setlist
 * ([isPositionShown], [setlistSlots]).
 */
@Composable
internal fun SongDetailsFullscreenStrip(
    holders: SongDetailsHolders,
    songs: List<Song>,
    pagerState: PagerState,
    steps: SongDetailsSteps,
    dock: SongDockState,
    setlistFileName: String?,
    setlistSlots: SetlistSlots?,
    isPositionShown: Boolean,
    userPreferences: UserPreferences?,
) {
    val playingOverrides by holders.overrides.playingOverrides.collectAsStateWithLifecycle()
    val inferredKeys by holders.songTextStore.inferredKeys.keys.collectAsStateWithLifecycle()
    val shouldShowChords = userPreferences?.areChordsEnabled != false
    val song = songs.getOrNull(pagerState.currentPage)
    val key = headerKeyOf(
        song = song,
        setlistFileName = setlistFileName,
        shouldShowChords = isKeyShown(shouldShowChords, setlistFileName),
        overrides = playingOverrides,
        songRenderer = holders.songRenderer,
        chordSpelling = userPreferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default,
        inferredKey = song?.let { inferredKeys[it.fileName] },
    )
    val capo = song?.takeIf { shouldShowChords }
        ?.let { songPlaybackOf(song = it, setlistFileName = setlistFileName, overrides = playingOverrides) }
        ?.takeIf { it.isCapoShownFor(userPreferences) }?.capo?.fret?.takeIf { it != 0 }
    SongFullscreenStrip(
        song = fullscreenSongOf(
            title = song?.title.orEmpty(),
            placeNote = setlistSlots?.noteByPage?.getOrNull(pagerState.currentPage),
            position = if (isPositionShown) songPositionText(setlistSlots, pagerState.currentPage, songs.size) else null,
            key = key?.takeIf { it.isNotBlank() }?.let { textResource(Res.string.song_details_dock_key_short, it) },
            capo = capo?.let { stringResource(Res.string.song_details_capo_short, it) },
        ),
        nextSongTitle = nextSongTitleOf(songs, pagerState, steps, setlistSlots),
        audienceController = holders.audienceController,
        controls = { SongFullscreenControls(steps, dock, onBackingPlayed = holders.preferencesController::rememberSongBackingPlayed) },
        onConfirmNextSong = { steps.stepForward(null) },
        onLeave = { holders.navigator.songFullscreen.leave() },
    )
}

/**
 * The title of the song the next press goes on to, while a step past the end of the one read waits for it to confirm that, after the
 * setlist's breaks on the way to it ([setlistSlots]).
 */
@Composable
internal fun nextSongTitleOf(songs: List<Song>, pagerState: PagerState, steps: SongDetailsSteps, setlistSlots: SetlistSlots?): String? {
    val nextPage = pagerState.targetPage + 1
    val title = songs.getOrNull(nextPage)?.title?.takeIf { steps.nextSongConfirmation.armedPage == pagerState.targetPage } ?: return null
    val breaks = setlistSlots?.breaksByPage?.getOrNull(nextPage).orEmpty().map { setlistBreakText(it) }
    return if (breaks.isEmpty()) title else (breaks + title).joinIsolated(" · ")
}
