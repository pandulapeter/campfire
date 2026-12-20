/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import com.pandulapeter.campfire.metronome.api.model.MediaSessionState

/**
 * What a platform without a service of its own for it (iOS's Now Playing, the browser's media session) shows of the media
 * session: the words the composition hands over ([onNotificationChanged]), as playing or paused as the engine and the
 * holder of a pause have it ([onStateChanged]). The state is followed apart from the words because the composition stops
 * collecting while the app is out of sight, which is when media controls are pressed: a pause made there keeps the words
 * last handed over, and is shown as paused until it is resumed, forgotten, or ended.
 *
 * The words are kept when a session ends, since one started again before the composition has seen the end is not handed
 * them again; what it has seen the end of, it takes back itself. To be called on one thread.
 *
 * @param show Shows the words, as paused where its second argument says so; called again with every change.
 * @param clear Takes down what is shown.
 */
class MediaSessionFace(
    private val show: (notification: MetronomeNotification, isPaused: Boolean) -> Unit,
    private val clear: () -> Unit,
) {

    private var notification: MetronomeNotification? = null

    /** The last state that says what to show, null while nothing is to be. */
    private var isPaused: Boolean? = null

    fun onNotificationChanged(notification: MetronomeNotification?) {
        if (notification == this.notification) return
        this.notification = notification
        draw()
    }

    fun onStateChanged(state: MediaSessionState) {
        isPaused = when (state) {
            MediaSessionState.PLAYING -> false
            MediaSessionState.PAUSED -> true
            // A backing starting, shown once it is heard, or a stop that may be a pause: what is shown stays.
            MediaSessionState.WAITING -> return
            MediaSessionState.ENDED -> null
        }
        draw()
    }

    private fun draw() {
        val notification = notification
        val isPaused = isPaused
        if (notification == null || isPaused == null) clear() else show(notification, isPaused)
    }
}
