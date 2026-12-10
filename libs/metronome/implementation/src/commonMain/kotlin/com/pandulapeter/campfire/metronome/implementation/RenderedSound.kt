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

import kotlin.math.roundToInt

/**
 * An accompaniment's sound rendered once for the output's rate, whatever the durations its hits are played for, and
 * played every time round the loop. [id] names it within its stream, for an output that keeps a copy of its own (the
 * web's buffers) to copy it once.
 *
 * A hit is damped where it is played, not where it is rendered: [samples] ring (or are held) for [holdFrames], long
 * enough for every hit of it the loop plays, and a hit played for less is damped from its own end over [releaseFrames]
 * by the output, while [reverb], the room alone, rings on into the release and then dies away as a room does, by
 * [reverbDecayDbPerSecond] ([Reverb.dampingCurve]). So a tempo step, whose durations change, renders nothing.
 *
 * Both are kept in 16 bits ([toSoundSamples]), half what floats hold for a long backing's sounds, and exactly what the
 * web's buffers were always copied from, so every platform plays the same values. No rendered sound comes near full
 * scale, so nothing is clipped; the quantization adds at most half a step (-96 dBFS) a sound.
 *
 * @param samples The dry sound of a voice that is damped, with its release after [holdFrames]; a drum's whole sound,
 *   reverb included, which no hit's duration touches.
 * @param reverb The reverb of [samples] alone, through its tail; null for a drum and for a voice with no send.
 * @param holdFrames How long [samples] sound before their own release; a hit played for as long or longer is not damped.
 *   [Int.MAX_VALUE] for a drum, which is never damped ([isDamped]).
 * @param cutsOpenHat Whether it strikes the closed hi-hat, which cuts short every [isOpenHat] sound struck before it.
 */
internal class RenderedSound(
    val id: Int,
    val samples: ShortArray,
    val cutsOpenHat: Boolean = false,
    val isOpenHat: Boolean = false,
    val reverb: ShortArray? = null,
    val holdFrames: Int = Int.MAX_VALUE,
    val releaseFrames: Int = 1,
    val reverbDecayDbPerSecond: Double = 0.0,
) {
    /**
     * How long after a hit's damping its [reverb] starts dying away: halfway through the release, where the room of a
     * sound fading out stops being fed by it in all but name. Picked by comparing envelopes with the sound rendered for its
     * duration (tested): from the damping a held pad's room would fall too soon, from the release's end too late.
     */
    val reverbDampDelayFrames
        get() = releaseFrames / 2

    /**
     * Whether a hit's duration damps it at all: a drum sounds its whole length, its room included, however short the step it
     * is struck on. It has no release to be damped over, so its duration would cut it, a step from a ringing sample to
     * silence heard as a pop on every hit.
     */
    val isDamped
        get() = holdFrames != Int.MAX_VALUE

    /** Where a hit played for [durationFrames] is damped, in frames after its start; null where it plays as rendered. */
    fun dampFrameOf(durationFrames: Int) = durationFrames.takeIf { isDamped && it < holdFrames }
}

/** What a 16-bit sample of a [RenderedSound] is multiplied by to be read as a float: the exact inverse of [toSoundSamples]. */
internal const val SAMPLE_SCALE_INVERSE = 1f / Short.MAX_VALUE

/** These samples in 16 bits, clamped to full scale, as a [RenderedSound] keeps them. */
internal fun FloatArray.toSoundSamples() = ShortArray(size) { (this[it].coerceIn(-1f, 1f) * Short.MAX_VALUE).roundToInt().toShort() }
