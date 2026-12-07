/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.api.model

/**
 * Everything the click needs, complete: the engine reads no settings of its own.
 *
 * @param bpm Clicks of the bar per minute, within [BPM_RANGE].
 * @param beatLevels One per beat of [timeSignature]; a list of another length is padded or cut to fit it, the padding
 *   taken from the signature's defaults.
 * @param volume From 0 to 1, on top of the system's own volume; at 0 the clock and the beats go on with nothing
 *   sounding, for the visual beat and the haptics alone - which is why such a click only outlives the app leaving the
 *   front where the haptics do, see [canSound]. Only the clicks: an [accompaniment]'s hits have levels of their own, and
 *   its count-in sounds at full volume where this is zero.
 * @param accompaniment Hits looped beside the clicks on the same clock, a backing track; null for the click alone.
 * @param isClickSounding Whether the clicks sound, for a backing played without them: false keeps them counting (the
 *   beats, an accompaniment's count-in) with nothing heard or felt of them, the backing's own switch beside the
 *   click's, so that either layer turns on and off without the other noticing.
 */
public data class MetronomePattern(
    val bpm: Int,
    val timeSignature: TimeSignature = TimeSignature.COMMON_TIME,
    val beatLevels: List<BeatLevel> = timeSignature.defaultBeatLevels(),
    val subdivision: Subdivision = Subdivision.NONE,
    val sound: MetronomeSound = MetronomeSound.CLICK,
    val volume: Float = 1f,
    val accompaniment: Accompaniment? = null,
    val isClickSounding: Boolean = true,
) {

    /** The level of the beat at [index] of the bar, whatever the length of [beatLevels]. */
    public fun beatLevel(index: Int): BeatLevel = beatLevels.getOrNull(index) ?: timeSignature.defaultBeatLevels()[index]

    /**
     * Whether a beat of this pattern can be felt: the clicks sound ([isClickSounding], at any [volume]) and at least one
     * beat of the bar is not muted. An [accompaniment] is never felt, only its clicks are, so a backing played without
     * them vibrates nothing (beyond its count-in). A subdivision carries its beat's level, so it never makes a muted bar
     * felt.
     */
    val canBeFelt: Boolean
        get() = isClickSounding && (0 until timeSignature.beats).any { beatLevel(it) != BeatLevel.MUTED }

    /**
     * Whether anything of this pattern is ever heard: clicks that sound at a volume above zero with a beat not muted, or
     * an [accompaniment] that can, which is what keeps a backing played without its clicks from being taken for silence.
     */
    val canSound: Boolean
        get() = isClickSounding && volume > 0f && (0 until timeSignature.beats).any { beatLevel(it) != BeatLevel.MUTED } ||
            accompaniment?.canSound == true

    public companion object {
        public val BPM_RANGE: IntRange = 30..300
        public const val DEFAULT_BPM: Int = 120

        public fun coerceBpm(bpm: Int): Int = bpm.coerceIn(BPM_RANGE)
    }
}
