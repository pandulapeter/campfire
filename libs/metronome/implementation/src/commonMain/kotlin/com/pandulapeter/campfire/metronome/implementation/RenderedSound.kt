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
 * An accompaniment's sound rendered once for the output's rate, whatever the durations its hits are played for, and
 * played every time round the loop. [id] names it within its stream, for an output that keeps a copy of its own (the
 * web's buffers) to copy it once.
 *
 * A hit is damped where it is played, not where it is rendered: [samples] ring (or are held) for [holdFrames], long
 * enough for every hit of it the loop plays, and a hit played for less is damped from its own end over [releaseFrames]
 * by the output, while [reverb], the room alone, rings on into the release and then dies away as a room does, by
 * [reverbDecayDbPerSecond] ([Reverb.dampingCurve]). So a tempo step, whose durations change, renders nothing.
 *
 * @param samples The dry sound of a voice that is damped, with its release after [holdFrames]; a drum's whole sound,
 *   reverb included, which no hit's duration touches.
 * @param reverb The reverb of [samples] alone, through its tail; null for a drum and for a voice with no send.
 * @param holdFrames How long [samples] sound before their own release; a hit played for as long or longer is not damped.
 * @param cutsOpenHat Whether it strikes the closed hi-hat, which cuts short every [isOpenHat] sound struck before it.
 */
internal class RenderedSound(
    val id: Int,
    val samples: FloatArray,
    val cutsOpenHat: Boolean = false,
    val isOpenHat: Boolean = false,
    val reverb: FloatArray? = null,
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

    /** Where a hit played for [durationFrames] is damped, in frames after its start; null where it plays as rendered. */
    fun dampFrameOf(durationFrames: Int) = durationFrames.takeIf { it < holdFrames }
}
