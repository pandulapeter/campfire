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

import com.pandulapeter.campfire.metronome.api.model.MetronomeSound

/**
 * Mixes clicks and a phrase's hits into 16-bit PCM a chunk at a time, carrying a sound that does not end within one
 * chunk into the next, so that the output is the same however it is chunked. A hit faded out ([fadeOutHits]) ramps to
 * silence over [HIT_FADE_SECONDS] from the next frame rendered; nothing that has already been rendered is changed, so a
 * fade is never a cut. Every buffer is reused, so a chunk allocates nothing once the
 * voices have been rendered - which matters on Kotlin/Native, where a collection on the feeding thread is a gap in the
 * sound.
 */
internal class ClickMixer(private val sampleRate: Int) {

    private val voices = HashMap<Pair<MetronomeSound, ClickVoice>, FloatArray>()
    private val playing = ArrayList<PlayingSound>()
    private val fadeFrames = (HIT_FADE_SECONDS * sampleRate).toInt().coerceAtLeast(1)
    private var mixBuffer = FloatArray(0)

    /** The frame the next rendered sample is. */
    var position = 0L
        private set

    fun samplesOf(sound: MetronomeSound, voice: ClickVoice) = voices.getOrPut(sound to voice) {
        ClickSynthesizer.render(sound, voice, sampleRate)
    }

    /** Adds a click that starts at [frame], which a click due before [position] is moved up to. */
    fun add(frame: Long, sound: MetronomeSound, voice: ClickVoice, gain: Float) {
        playing += PlayingSound(samplesOf(sound, voice), maxOf(frame, position), gain, isHit = false)
    }

    /** Adds a phrase's hit that starts at [frame], moved up to [position] where it is due before it. */
    fun addHit(frame: Long, samples: FloatArray, gain: Float) {
        playing += PlayingSound(samples, maxOf(frame, position), gain, isHit = true)
    }

    /** Fades out every hit that sounds from the next frame rendered, and drops those not yet started. */
    fun fadeOutHits() {
        playing.removeAll { it.isHit && it.startFrame >= position }
        playing.forEach { if (it.isHit && it.fadeFrom == null) it.fadeFrom = position }
    }

    fun render(output: ShortArray, frames: Int) {
        if (mixBuffer.size < frames) mixBuffer = FloatArray(frames)
        mixBuffer.fill(0f, 0, frames)
        val end = position + frames
        val iterator = playing.iterator()
        while (iterator.hasNext()) {
            val sound = iterator.next()
            if (sound.startFrame >= end) continue
            val firstOutput = (sound.startFrame - position).coerceAtLeast(0).toInt()
            val firstSample = (position - sound.startFrame).coerceAtLeast(0).toInt()
            val count = minOf(frames - firstOutput, sound.samples.size - firstSample)
            val fadeFrom = sound.fadeFrom
            if (fadeFrom == null) {
                for (index in 0 until count) {
                    mixBuffer[firstOutput + index] += sound.samples[firstSample + index] * sound.gain
                }
            } else {
                for (index in 0 until count) {
                    val fade = 1f - (position + firstOutput + index - fadeFrom).toFloat() / fadeFrames
                    if (fade <= 0f) break
                    mixBuffer[firstOutput + index] += sound.samples[firstSample + index] * sound.gain * fade
                }
            }
            if (sound.startFrame + sound.samples.size <= end || fadeFrom != null && fadeFrom + fadeFrames <= end) iterator.remove()
        }
        for (index in 0 until frames) {
            output[index] = (mixBuffer[index].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        position = end
    }

    private class PlayingSound(
        val samples: FloatArray,
        val startFrame: Long,
        val gain: Float,
        val isHit: Boolean,
    ) {
        var fadeFrom: Long? = null
    }

    companion object {
        const val HIT_FADE_SECONDS = 0.02
    }
}
