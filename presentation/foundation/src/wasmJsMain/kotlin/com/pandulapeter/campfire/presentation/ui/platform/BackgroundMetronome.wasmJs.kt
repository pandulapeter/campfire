/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.campfire.presentation.ui.platform

import com.pandulapeter.campfire.metronome.api.model.MediaSessionState
import kotlinx.coroutines.await
import kotlin.io.encoding.Base64
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.Promise

/**
 * The browser's media session for a playing click, where the browser has one: the title, the artist, and the picture in
 * whatever the browser shows for a page playing sound, as playing or, for a song's backing whose pause is held, as paused
 * ([MediaSessionFace]), and its play, pause, and stop. A best effort - browsers show a session reliably only for a media
 * element, and Web Audio is not one - which is also why nothing depends on it.
 *
 * Given its words by the composition, which has them in the app's language, and where the engine stands by the web shell
 * ([onSessionStateChanged]), since a hidden tab's composition stops collecting, and a hidden tab is when the browser's
 * media controls are used.
 */
object WebMetronomeNotifier : MetronomeNotifier {

    private val face = MediaSessionFace(
        show = { notification, isPaused ->
            setMediaSession(
                title = notification.title,
                artist = notification.artist,
                artworkUrl = notification.artwork?.let(::artworkUrlOf),
                artworkType = ARTWORK_TYPE,
                playbackState = if (isPaused) "paused" else "playing",
            )
        },
        clear = ::clearMediaSession,
    )

    /** The picture last shown as an address and the bytes it is of, so that a pause or a resume does not encode it again. */
    private var artworkUrl: Pair<ByteArray, String>? = null

    private fun artworkUrlOf(artwork: ByteArray) = artworkUrl?.takeIf { it.first === artwork }?.second
        ?: "data:$ARTWORK_TYPE;base64,${Base64.encode(artwork)}".also { artworkUrl = artwork to it }

    override fun onMetronomeNotificationChanged(notification: MetronomeNotification?) = face.onNotificationChanged(notification)

    fun onSessionStateChanged(state: MediaSessionState) = face.onStateChanged(state)

    /**
     * Calls the function of the action pressed ([onPlay], [onPause], or [onStop]) at every press of the media session's,
     * for as long as the caller is not cancelled. A Kotlin lambda cannot be handed to a `js(...)` block, so every press
     * comes back as a promise of its own, answering the action pressed.
     */
    suspend fun forEachRequest(onPlay: () -> Unit, onPause: () -> Unit, onStop: () -> Unit) {
        while (true) {
            when (awaitMediaSessionAction().await<JsString>().toString()) {
                "play" -> onPlay()
                "pause" -> onPause()
                else -> onStop()
            }
        }
    }
}

/** `MetronomeNotification.artwork`'s format. */
private const val ARTWORK_TYPE = "image/jpeg"

private fun setMediaSession(title: String, artist: String, artworkUrl: String?, artworkType: String, playbackState: String): Unit = js(
    """{
        if (!('mediaSession' in navigator) || typeof MediaMetadata === 'undefined') return;
        navigator.mediaSession.metadata = new MediaMetadata({
            title: title,
            artist: artist,
            artwork: artworkUrl ? [{ src: artworkUrl, type: artworkType }] : [],
        });
        navigator.mediaSession.playbackState = playbackState;
    }"""
)

private fun clearMediaSession(): Unit = js(
    """{
        if (!('mediaSession' in navigator)) return;
        navigator.mediaSession.metadata = null;
        navigator.mediaSession.playbackState = 'none';
    }"""
)

private fun awaitMediaSessionAction(): Promise<JsString> = js(
    """new Promise(function (resolve) {
        if (!('mediaSession' in navigator)) return;
        ['play', 'pause', 'stop'].forEach(function (action) {
            try {
                navigator.mediaSession.setActionHandler(action, function () { resolve(action); });
            } catch (error) {
                // An action this browser does not know is simply not offered.
            }
        });
    })"""
)
