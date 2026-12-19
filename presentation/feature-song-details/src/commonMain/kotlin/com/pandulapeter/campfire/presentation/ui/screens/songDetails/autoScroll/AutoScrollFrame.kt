/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll

/** What a frame of playing does. */
internal enum class AutoScrollFrame { WAIT, END, PLAY }

/**
 * A frame's [AutoScrollFrame]: wait for a layout still to come; at the song's end, or on a song laid out with nothing to
 * play, end unless [holdsAtEnd] (a setlist played through waits there for the next song); else play.
 */
internal fun autoScrollFrameOf(hasTrack: Boolean, isLaidOut: Boolean, canScrollForward: Boolean, holdsAtEnd: Boolean) = when {
    !hasTrack && !isLaidOut -> AutoScrollFrame.WAIT
    !hasTrack || !canScrollForward -> if (holdsAtEnd) AutoScrollFrame.WAIT else AutoScrollFrame.END
    else -> AutoScrollFrame.PLAY
}
