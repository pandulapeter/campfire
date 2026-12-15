/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection

/**
 * What the timing lines of a song's page do with their metronome button: [followed] is the change of tempo or time the
 * click plays now (-1 the song's opening), [onPick] sets the click to the change of that index until the reader moves
 * on, which [canPick] is false for while the song's backing plays in its own tempo and time, and [indexOf] numbers a line among the song's changes, -1 for the opening's line. Read while composing, so a line
 * follows [followed] as it changes.
 */
@Stable
class SongTimingPicks(
    val followed: () -> Int,
    val canPick: () -> Boolean,
    val onPick: (index: Int) -> Unit,
    val indexOf: (RenderSection.Timing) -> Int,
)

/** The [SongTimingPicks] of the song on screen: song details' alone, so that a timing line anywhere else has no button. */
val LocalSongTimingPicks = compositionLocalOf<SongTimingPicks?> { null }
