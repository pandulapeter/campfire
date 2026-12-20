/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire

import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.HeldPauseState
import com.pandulapeter.campfire.metronome.api.model.MediaSessionState
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.mediaSessionStateOf
import com.pandulapeter.campfire.metronome.api.model.mediaSessionStates
import com.pandulapeter.campfire.metronome.api.pauseFromSession
import com.pandulapeter.campfire.metronome.api.playFromSession
import com.pandulapeter.campfire.metronome.api.stopFromSession
import com.pandulapeter.campfire.presentation.ui.platform.MediaSessionFace
import com.pandulapeter.campfire.presentation.ui.platform.MetronomeNotification
import com.pandulapeter.campfire.presentation.ui.platform.MetronomeNotifier
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import platform.Foundation.NSData
import platform.Foundation.create
import platform.MediaPlayer.MPMediaItemArtwork
import platform.MediaPlayer.MPMediaItemPropertyArtist
import platform.MediaPlayer.MPMediaItemPropertyArtwork
import platform.MediaPlayer.MPMediaItemPropertyTitle
import platform.MediaPlayer.MPNowPlayingInfoCenter
import platform.MediaPlayer.MPNowPlayingInfoPropertyPlaybackRate
import platform.MediaPlayer.MPNowPlayingPlaybackStatePaused
import platform.MediaPlayer.MPNowPlayingPlaybackStatePlaying
import platform.MediaPlayer.MPNowPlayingPlaybackStateStopped
import platform.MediaPlayer.MPRemoteCommand
import platform.MediaPlayer.MPRemoteCommandCenter
import platform.MediaPlayer.MPRemoteCommandHandlerStatusSuccess
import platform.UIKit.UIApplication
import platform.UIKit.UIBackgroundTaskInvalid
import platform.UIKit.UIImage
import kotlin.time.Duration.Companion.seconds

/**
 * The lock screen's and Control Center's face of a playing click: Now Playing with the song, its picture, and the tempo,
 * in the language chosen in the app, and the remote commands. A song's backing paused, by Pause (which is also what
 * headphones send) or by a call, stays there as paused, whose Play resumes it as the app's own does; a plain click holds
 * no pause and goes with it, as a Stop has either go ([MediaSessionFace]). It only draws and answers: the audio session,
 * the background audio, and the interruptions are the audio output's (see :libs:metronome:implementation), so a click
 * stops for a call whether or not this is around, and other apps' audio may come back during a pause.
 *
 * One per process, created after Koin.
 */
class IosMetronomeNotifier(private val metronome: Metronome) : MetronomeNotifier {

    private val scope = MainScope()
    private val commandTargets = mutableListOf<Pair<MPRemoteCommand, Any>>()
    private val face = MediaSessionFace(show = ::show, clear = ::clear)

    /** The picture last shown and the bytes it was made of, so that a pause does not decode it again. */
    private var artwork: Pair<ByteArray, MPMediaItemArtwork?>? = null

    init {
        scope.launch { mediaSessionStates(metronome.playback, metronome.pauseState).collect(face::onStateChanged) }
    }

    override fun onMetronomeNotificationChanged(notification: MetronomeNotification?) = face.onNotificationChanged(notification)

    private fun show(notification: MetronomeNotification, isPaused: Boolean) {
        val center = MPNowPlayingInfoCenter.defaultCenter()
        center.nowPlayingInfo = buildMap<Any?, Any?> {
            put(MPMediaItemPropertyTitle, notification.title)
            put(MPMediaItemPropertyArtist, notification.artist)
            put(MPNowPlayingInfoPropertyPlaybackRate, if (isPaused) 0.0 else 1.0)
            notification.artwork?.let(::artworkOf)?.let { put(MPMediaItemPropertyArtwork, it) }
        }
        center.playbackState = if (isPaused) MPNowPlayingPlaybackStatePaused else MPNowPlayingPlaybackStatePlaying
        if (commandTargets.isEmpty()) {
            val commands = MPRemoteCommandCenter.sharedCommandCenter()
            answer(commands.playCommand, ::play)
            answer(commands.pauseCommand, metronome::pauseFromSession)
            answer(commands.stopCommand, metronome::stopFromSession)
            answer(commands.togglePlayPauseCommand) {
                val state = mediaSessionStateOf(metronome.playback.value, metronome.pauseState.value)
                if (state == MediaSessionState.PAUSED) play() else metronome.pauseFromSession()
            }
        }
    }

    private fun answer(command: MPRemoteCommand, onPress: () -> Unit) {
        command.enabled = true
        commandTargets += command to command.addTargetWithHandler {
            onPress()
            MPRemoteCommandHandlerStatusSuccess
        }
    }

    /**
     * Resumes the held pause. The press wakes an app suspended while it was paused, with nothing playing yet to keep it
     * awake: it is held awake until the click is heard, since the loop may have to be rendered again first.
     */
    private fun play() {
        if (metronome.pauseState.value == HeldPauseState.PAUSED) {
            val application = UIApplication.sharedApplication
            var task = UIBackgroundTaskInvalid
            val end = {
                if (task != UIBackgroundTaskInvalid) application.endBackgroundTask(task)
                task = UIBackgroundTaskInvalid
            }
            task = application.beginBackgroundTaskWithName("Resume backing") { end() }
            scope.launch {
                withTimeoutOrNull(RESUME_TIMEOUT) { metronome.playback.first { it is MetronomePlayback.Playing } }
                end()
            }
        }
        metronome.playFromSession()
    }

    @OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
    private fun artworkOf(bytes: ByteArray): MPMediaItemArtwork? {
        artwork?.let { (shownBytes, shown) -> if (shownBytes === bytes) return shown }
        val image = bytes.usePinned { UIImage.imageWithData(NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong())) }
        return image?.let { MPMediaItemArtwork(boundsSize = it.size) { _ -> it } }.also { artwork = bytes to it }
    }

    private fun clear() {
        val center = MPNowPlayingInfoCenter.defaultCenter()
        center.nowPlayingInfo = null
        center.playbackState = MPNowPlayingPlaybackStateStopped
        commandTargets.forEach { (command, target) -> command.removeTarget(target) }
        commandTargets.clear()
    }

    private companion object {
        val RESUME_TIMEOUT = 10.seconds
    }
}
