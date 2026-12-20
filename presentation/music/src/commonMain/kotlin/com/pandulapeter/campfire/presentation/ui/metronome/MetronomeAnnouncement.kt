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

/** What [MetronomeNotificationEffect] tells the shell, told again whenever it changes. */
internal data class MetronomeAnnouncement(
    val notification: MetronomeNotification?,
    val sessionState: MediaSessionState,
)

/**
 * The announcement due: keyed on the session's state as well as the words, since a pause and its resume read the same
 * until a beat is heard, yet the resume needs the Android service in the foreground while the app still is; and null,
 * nothing said, while the app is not started, so that a return says it again, for a paused service Android ended in the
 * meantime.
 */
internal fun metronomeAnnouncementOf(
    notification: MetronomeNotification?,
    sessionState: MediaSessionState,
    isStarted: Boolean,
): MetronomeAnnouncement? = if (isStarted) MetronomeAnnouncement(notification, sessionState) else null
