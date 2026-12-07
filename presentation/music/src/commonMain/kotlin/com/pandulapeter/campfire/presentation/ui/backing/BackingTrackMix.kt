/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import androidx.compose.runtime.Immutable

/**
 * The groovebox's mute, solo, and volume of each track of the style it plays, by the track's index: the session's,
 * never written into the draft or kept past the process, since the format has no word for a track's level and the mix
 * a player keeps is the per-device one by kind (`BackingMixer`). A track it says nothing of is heard at full volume.
 */
@Immutable
data class BackingTrackMix(val tracks: List<BackingTrackLevel> = emptyList()) {

    /** Whether any track is soloed, which silences every track that is not. */
    val isSoloing get() = tracks.any { it.isSoloed }

    /** The mix of the track at [index]. */
    fun of(index: Int) = tracks.getOrNull(index) ?: BackingTrackLevel()

    /** Whether the track at [index] is heard: not muted, and soloed where any is. */
    fun isHeard(index: Int) = of(index).let { !it.isMuted && (!isSoloing || it.isSoloed) }

    /** How loud the track at [index] plays, from 0 to 1. */
    fun levelOf(index: Int) = if (isHeard(index)) of(index).volume.coerceIn(0f, 1f) else 0f

    /** This mix with the track at [index] changed by [change]. */
    fun withTrack(index: Int, change: BackingTrackLevel.() -> BackingTrackLevel) = copy(
        tracks = List(maxOf(tracks.size, index + 1)) { if (it == index) of(it).change() else of(it) }.dropLastWhile { it == BackingTrackLevel() },
    )

    /** This mix once the track at [index] is taken out of the style, the tracks after it moving up a place. */
    fun withoutTrack(index: Int) = copy(tracks = tracks.filterIndexed { trackIndex, _ -> trackIndex != index })
}

/** A track's place in [BackingTrackMix]: its [volume] (0 to 1), kept through a mute, and whether it is muted or soloed. */
@Immutable
data class BackingTrackLevel(
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val isSoloed: Boolean = false,
)
