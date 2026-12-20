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
import kotlin.test.Test
import kotlin.test.assertEquals

class MediaSessionFaceTest {

    /** What is on the lock screen now, null for nothing. */
    private var shown: String? = null

    private val face = MediaSessionFace(
        show = { notification, isPaused -> shown = "${notification.title} ${if (isPaused) "paused" else "playing"}" },
        clear = { shown = null },
    )

    @Test
    fun `a pause made with the composition asleep keeps the song as paused and its resume plays it`() {
        face.onNotificationChanged(words("House"))
        face.onStateChanged(MediaSessionState.PLAYING)
        assertEquals("House playing", shown)
        // The engine has stopped, and the holder has yet to say that it is a pause.
        face.onStateChanged(MediaSessionState.WAITING)
        assertEquals("House playing", shown)
        face.onStateChanged(MediaSessionState.PAUSED)
        assertEquals("House paused", shown)
        face.onStateChanged(MediaSessionState.PLAYING)
        assertEquals("House playing", shown)
    }

    @Test
    fun `a pause forgotten or a click stopped takes everything down`() {
        face.onNotificationChanged(words("House"))
        face.onStateChanged(MediaSessionState.PAUSED)
        face.onStateChanged(MediaSessionState.ENDED)
        assertEquals(null, shown)
    }

    @Test
    fun `a backing starting is shown once it is heard`() {
        face.onNotificationChanged(words("House"))
        face.onStateChanged(MediaSessionState.WAITING)
        assertEquals(null, shown)
        face.onStateChanged(MediaSessionState.PLAYING)
        assertEquals("House playing", shown)
    }

    @Test
    fun `one started again before the composition saw the end keeps its words and the next song never shows them`() {
        face.onNotificationChanged(words("House"))
        face.onStateChanged(MediaSessionState.PLAYING)
        face.onStateChanged(MediaSessionState.ENDED)
        face.onStateChanged(MediaSessionState.PLAYING)
        assertEquals("House playing", shown)
        face.onStateChanged(MediaSessionState.ENDED)
        face.onNotificationChanged(null)
        face.onStateChanged(MediaSessionState.PLAYING)
        assertEquals(null, shown)
        face.onNotificationChanged(words("Greensleeves"))
        assertEquals("Greensleeves playing", shown)
    }

    private fun words(title: String) = MetronomeNotification(channelName = "", title = title, artist = "", stopLabel = "", pauseLabel = "", resumeLabel = "", artwork = null, isBacking = true)
}
