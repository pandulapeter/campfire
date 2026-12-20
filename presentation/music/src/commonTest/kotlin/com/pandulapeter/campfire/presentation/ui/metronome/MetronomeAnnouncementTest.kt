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

import com.pandulapeter.campfire.metronome.api.model.MediaSessionState
import com.pandulapeter.campfire.presentation.ui.platform.MetronomeNotification
import kotlin.test.Test
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class MetronomeAnnouncementTest {

    private val words = MetronomeNotification(
        channelName = "Metronome",
        title = "House of the Rising Sun",
        artist = "Traditional American",
        stopLabel = "Stop",
        pauseLabel = "Pause",
        resumeLabel = "Resume",
        artwork = null,
        isBacking = true,
    )

    @Test
    fun `a resume is told to the shell again although its words are those of its pause`() {
        assertNotEquals(
            metronomeAnnouncementOf(words, MediaSessionState.PAUSED, isStarted = true),
            metronomeAnnouncementOf(words, MediaSessionState.PLAYING, isStarted = true),
            "The service would not be started for a resume until it is heard, by when the app may be in the background.",
        )
    }

    @Test
    fun `nothing is told while the app is in the background so that a return tells it again`() {
        assertNull(metronomeAnnouncementOf(words, MediaSessionState.PAUSED, isStarted = false))
    }
}
