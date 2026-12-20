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
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.test.Test
import kotlin.test.assertEquals

class WebMetronomeNotifierTest {

    @Test
    fun `a paused backing stays in the browser’s media session with its picture and leaves with its end`() {
        WebMetronomeNotifier.onMetronomeNotificationChanged(
            MetronomeNotification(
                channelName = "",
                title = "House",
                artist = "Traditional",
                stopLabel = "",
                pauseLabel = "",
                resumeLabel = "",
                artwork = byteArrayOf(1, 2, 3),
                isBacking = true,
            ),
        )
        WebMetronomeNotifier.onSessionStateChanged(MediaSessionState.PLAYING)
        assertEquals("playing House data:image/jpeg;base64,AQID", shown())
        WebMetronomeNotifier.onSessionStateChanged(MediaSessionState.PAUSED)
        assertEquals("paused House data:image/jpeg;base64,AQID", shown())
        WebMetronomeNotifier.onSessionStateChanged(MediaSessionState.ENDED)
        assertEquals("none", shown())
    }
}

private fun shown(): String = js(
    """{
        const session = navigator.mediaSession;
        return session.metadata ? session.playbackState + ' ' + session.metadata.title + ' ' + session.metadata.artwork[0].src : session.playbackState;
    }"""
)
