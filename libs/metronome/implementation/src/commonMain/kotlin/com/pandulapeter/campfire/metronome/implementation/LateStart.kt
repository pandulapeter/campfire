/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.implementation

/**
 * Where an output that schedules on a clock of its own (the web's) starts an accompaniment's hit: [offset] seconds into
 * its sound, at [time] + [offset], its damping still counted from [time].
 */
internal data class LateStart(
    val time: Double,
    val offset: Double,
) {
    companion object {

        /** How late a hit may be and still play from its start, at once. */
        const val LATE_SECONDS = 0.005

        /** How long a held sound has to go on sounding for a late start to be worth it. */
        const val MIN_LATE_SECONDS = 0.1

        /**
         * Where a hit of [sound] due at [time], damped [dampFrames] after it, starts with the clock at [now], or null where
         * it is dropped. Up to [LATE_SECONDS] late it plays from its start, at once. Later than that (the page stalled
         * across its beat), a drum would only be heard out of time, but a damped voice, a pad or a bass held for the bar,
         * is mostly the rest of its sound: it starts where it would be by now, while it still sounds for
         * [MIN_LATE_SECONDS], up to its damping's end or its sound's.
         */
        fun of(time: Double, now: Double, sound: RenderedSound, dampFrames: Int?, sampleRate: Int): LateStart? {
            if (time >= now - LATE_SECONDS) return LateStart(time = maxOf(time, now), offset = 0.0)
            val isDamped = sound.reverb != null || sound.holdFrames != Int.MAX_VALUE
            if (!isDamped) return null
            val soundEnd = time + sound.samples.size.toDouble() / sampleRate
            val dampingEnd = dampFrames?.let { time + (it + sound.releaseFrames).toDouble() / sampleRate }
            val end = if (dampingEnd != null && dampingEnd < soundEnd) dampingEnd else soundEnd
            return if (end - now >= MIN_LATE_SECONDS) LateStart(time = time, offset = now - time) else null
        }
    }
}
