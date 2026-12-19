/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songBacking

/** What Space does on a song (`KeyShortcut.PLAY`), see [spaceActionOf]. */
enum class SpaceAction {
    PAUSE_BACKING,
    TOGGLE_AUTO_SCROLL,
    START_BACKING,
    NONE,
}

/**
 * What Space does on the song being read: pauses its backing while that plays (counting in, or waiting for the bar it was
 * moved to, included; a tab looping alone stops), resumes one paused ([isBackingPaused]), else plays and stops it
 * scrolling by itself where that is running or offered ([isAutoScrollTaking]), else plays its backing from the loop's
 * first bar where it has one ([hasBacking]), else nothing. A backing playing takes auto scroll away, so the two never both
 * want the key, and one paused keeps it, so that Space goes on and off as the backing button does.
 */
fun spaceActionOf(
    isBackingActive: Boolean,
    isBackingPaused: Boolean,
    isAutoScrollTaking: Boolean,
    hasBacking: Boolean,
) = when {
    isBackingActive -> SpaceAction.PAUSE_BACKING
    isBackingPaused && hasBacking -> SpaceAction.START_BACKING
    isAutoScrollTaking -> SpaceAction.TOGGLE_AUTO_SCROLL
    hasBacking -> SpaceAction.START_BACKING
    else -> SpaceAction.NONE
}
