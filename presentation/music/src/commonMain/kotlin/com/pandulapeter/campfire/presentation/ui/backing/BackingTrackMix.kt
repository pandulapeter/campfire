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
import com.pandulapeter.campfire.chordpro.backing.BackingStyle

/**
 * The groovebox's mute, solo, and volume of each track of the style it plays, by the track's index. None of
 * it is written into the draft's text, since the format has no word for a track's level; the Backing screen's volumes are
 * kept beside its draft ([BackingDraft.keepTrackVolumes]), and its mutes and solos are the session's. A track it says nothing of is heard at full volume.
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

    /** This mix once a track is put in at [index], heard at full volume, the tracks from it on moving down a place. */
    fun withTrackInserted(index: Int) = copy(tracks = if (index >= tracks.size) tracks else tracks.take(index) + BackingTrackLevel() + tracks.drop(index))

    /** This mix once the style's tracks stand in [order], their indices as they stood: each keeps its own level. */
    fun withTrackOrder(order: List<Int>) = copy(tracks = order.map(::of).dropLastWhile { it == BackingTrackLevel() })

    /**
     * This mix kept in step with a draft whose style an undo or a redo turned from [before] into [after], as the edit
     * itself kept it: another style clears it, as a style picked does; a track more or fewer of the same style puts in or
     * takes out a place where the two track lists first differ, so an undone removal gives the tracks after it their
     * mutes back; the same tracks in another order take their levels along; anything else keeps it.
     */
    fun alignedTo(before: BackingStyle?, after: BackingStyle?): BackingTrackMix {
        if (before?.name != after?.name) return BackingTrackMix()
        if (before == null || after == null) return this
        val shared = minOf(before.tracks.size, after.tracks.size)
        val index = (0 until shared).firstOrNull { before.tracks[it] != after.tracks[it] } ?: shared
        return when (after.tracks.size - before.tracks.size) {
            1 -> withTrackInserted(index)
            -1 -> withoutTrack(index)
            0 -> orderOf(before, after)?.let(::withTrackOrder) ?: this
            else -> this
        }
    }

    /** The places in [before] of the tracks of [after], or null where they are not the same tracks. */
    private fun orderOf(before: BackingStyle, after: BackingStyle): List<Int>? {
        val left = before.tracks.indices.toMutableList()
        return after.tracks.map { track ->
            val index = left.firstOrNull { before.tracks[it] == track } ?: return null
            left -= index
            index
        }
    }
}

/** A track's place in [BackingTrackMix]: its [volume] (0 to 1), kept through a mute, and whether it is muted or soloed. */
@Immutable
data class BackingTrackLevel(
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val isSoloed: Boolean = false,
)
