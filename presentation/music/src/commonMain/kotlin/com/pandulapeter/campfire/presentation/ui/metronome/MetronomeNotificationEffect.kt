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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.domain.api.catalogue.GetStoredCoverArtUseCase
import com.pandulapeter.campfire.metronome.api.model.MediaSessionState
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.mediaSessionStateOf
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_notification_title
import com.pandulapeter.campfire.presentation.resources.metronome
import com.pandulapeter.campfire.presentation.resources.metronome_notification_channel
import com.pandulapeter.campfire.presentation.resources.metronome_stop
import com.pandulapeter.campfire.presentation.resources.song_details_backing_pause
import com.pandulapeter.campfire.presentation.resources.song_details_backing_resume
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.ui.components.KEY_SEPARATOR
import com.pandulapeter.campfire.presentation.ui.platform.LocalMetronomeNotifier
import com.pandulapeter.campfire.presentation.ui.platform.MetronomeNotification
import com.pandulapeter.campfire.presentation.ui.platform.MetronomeNotifier
import com.pandulapeter.campfire.presentation.ui.theme.appIconThemeColor
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song
import kotlinx.coroutines.flow.StateFlow

/**
 * Hands a playing click to the shell in the language chosen in the app, see [MetronomeNotifier], again on every change of
 * the session's state and every return to the front ([metronomeAnnouncementOf]), and says it is over only once it has
 * said it began: reported on the first frame of every composition, "nothing to show" would reach the Android shell of an
 * activity recreated over a click that is still playing.
 */
@Composable
fun MetronomeNotificationEffect(
    metronomeController: MetronomeController,
    songsByFileNameFlow: StateFlow<Map<String, Song>>,
    userPreferencesFlow: StateFlow<UserPreferences?>,
    getStoredCoverArt: GetStoredCoverArtUseCase,
) {
    val notifier = LocalMetronomeNotifier.current
    val playback by metronomeController.metronomePlayback.collectAsStateWithLifecycle()
    val pauseState by metronomeController.songBackingPlayback.pauseState.collectAsStateWithLifecycle()
    val userPreferences by userPreferencesFlow.collectAsStateWithLifecycle()
    val songsByFileName by songsByFileNameFlow.collectAsStateWithLifecycle()
    val pattern = (playback as? MetronomePlayback.Playing)?.pattern
    val song = (metronomeController.metronomeContext as? MetronomeContext.Song)?.let { songsByFileName[it.songFileName] }
    // Shown from the press of a song's backing, before its loop is arranged, so that the service is in the foreground
    // while the app still is, and kept while its pause is held.
    val sessionState = mediaSessionStateOf(playback, pauseState)
    val artwork = rememberMediaArtwork(
        isShown = sessionState != MediaSessionState.ENDED,
        coverArtUrl = song?.coverArtUrl?.takeIf { userPreferences?.isCoverArtEnabled == true && it.isNotBlank() },
        logoColor = userPreferences.appIconThemeColor,
        getStoredCoverArt = getStoredCoverArt,
        memory = metronomeController.mediaArtworkMemory,
    )
    val notification = if (sessionState == MediaSessionState.ENDED) null else {
        val nowPlaying = metronomeNowPlayingOf(
            pattern = pattern,
            songTitle = song?.title,
            songArtist = song?.artist,
            tempoAndMeter = pattern?.let { "${stringResource(Res.string.song_details_tempo, it.bpm.toString())} $KEY_SEPARATOR ${it.timeSignature}" },
            metronomeTitle = stringResource(Res.string.metronome),
            backingTitle = stringResource(Res.string.backing_notification_title),
        )
        MetronomeNotification(
            channelName = stringResource(Res.string.metronome_notification_channel),
            title = nowPlaying.title,
            artist = nowPlaying.artist,
            stopLabel = stringResource(Res.string.metronome_stop),
            pauseLabel = stringResource(Res.string.song_details_backing_pause),
            resumeLabel = stringResource(Res.string.song_details_backing_resume),
            artwork = artwork,
            isBacking = nowPlaying.isBacking,
        )
    }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val announcement = metronomeAnnouncementOf(notification, sessionState, isStarted = lifecycleState.isAtLeast(Lifecycle.State.STARTED))
    var hasShown by remember { mutableStateOf(false) }
    LaunchedEffect(announcement) {
        if (announcement == null) return@LaunchedEffect
        val notification = announcement.notification
        if (notification != null) {
            hasShown = true
            notifier.onMetronomeNotificationChanged(notification)
        } else if (hasShown) {
            hasShown = false
            notifier.onMetronomeNotificationChanged(null)
        }
    }
}
