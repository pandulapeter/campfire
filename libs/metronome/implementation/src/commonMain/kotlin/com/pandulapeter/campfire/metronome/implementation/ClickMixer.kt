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
 * Mixes clicks, a phrase's hits, and an accompaniment's into 16-bit PCM a chunk at a time, carrying a sound that does not
 * end within one chunk into the next, so that the output is the same however it is chunked. A faded sound ramps to
 * silence over [HIT_FADE_SECONDS] from the frame its fade starts at (never one already rendered, so a fade is never a
 * cut), and one not yet started by then is dropped; the phrase's and the accompaniment's are faded apart, each being a
 * layer of its own. Every buffer is reused, so a chunk allocates nothing once the voices have been rendered - which
 * matters on Kotlin/Native, where a collection on the feeding thread is a gap in the sound.
 */
internal class ClickMixer(private val sampleRate: Int) {

    private val voices = HashMap<Pair<MetronomeSound, ClickVoice>, FloatArray>()
    private val playing = ArrayList<PlayingSound>()
    private val fadeFrames = (HIT_FADE_SECONDS * sampleRate).toInt().coerceAtLeast(1)
    private val cutFrames = (OPEN_HAT_CUT_SECONDS * sampleRate).toInt().coerceAtLeast(1)
    private var mixBuffer = FloatArray(0)

    /** The frame the next rendered sample is. */
    var position = 0L
        private set

    fun samplesOf(sound: MetronomeSound, voice: ClickVoice) = voices.getOrPut(sound to voice) {
        ClickSynthesizer.render(sound, voice, sampleRate)
    }

    /** Adds a click that starts at [frame], which a click due before [position] is moved up to. */
    fun add(frame: Long, sound: MetronomeSound, voice: ClickVoice, gain: Float) {
        playing += PlayingSound(samplesOf(sound, voice), maxOf(frame, position), gain, Layer.CLICK)
    }

    /** Adds a phrase's hit that starts at [frame], moved up to [position] where it is due before it. */
    fun addHit(frame: Long, samples: FloatArray, gain: Float) {
        playing += PlayingSound(samples, maxOf(frame, position), gain, Layer.PHRASE)
    }

    /**
     * Adds an accompaniment's hit that starts at [frame], moved up to [position] where it is due before it; a closed
     * hi-hat cuts short every open one struck before it, as a hi-hat closing does.
     */
    fun addAccompaniment(frame: Long, sound: RenderedSound, gain: Float) {
        val start = maxOf(frame, position)
        if (sound.cutsOpenHat) playing.forEach { if (it.isOpenHat && it.startFrame < start) it.fadeFrom(start, cutFrames) }
        playing += PlayingSound(sound.samples, start, gain, Layer.ACCOMPANIMENT, sound.isOpenHat)
    }

    /** Fades out every phrase's hit that sounds from the next frame rendered, and drops those not yet started. */
    fun fadeOutHits() = fadeOut(Layer.PHRASE, position)

    /** Fades out the accompaniment from [frame] (or the next frame rendered, if later), dropping hits not started by then. */
    fun fadeOutAccompaniment(frame: Long) = fadeOut(Layer.ACCOMPANIMENT, maxOf(frame, position))

    private fun fadeOut(layer: Layer, from: Long) {
        playing.removeAll { it.layer == layer && it.startFrame >= from }
        playing.forEach { if (it.layer == layer) it.fadeFrom(from, fadeFrames) }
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
                // A fade may start later than this chunk (a cut hi-hat, an accompaniment ending at a bar line), and
                // holds the sound's level until then.
                for (index in 0 until count) {
                    val fade = minOf(1f, 1f - (position + firstOutput + index - fadeFrom).toFloat() / sound.fadeFrames)
                    if (fade <= 0f) break
                    mixBuffer[firstOutput + index] += sound.samples[firstSample + index] * sound.gain * fade
                }
            }
            if (sound.startFrame + sound.samples.size <= end || fadeFrom != null && fadeFrom + sound.fadeFrames <= end) iterator.remove()
        }
        for (index in 0 until frames) {
            output[index] = (mixBuffer[index].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        position = end
    }

    private enum class Layer { CLICK, PHRASE, ACCOMPANIMENT }

    private class PlayingSound(
        val samples: FloatArray,
        val startFrame: Long,
        val gain: Float,
        val layer: Layer,
        val isOpenHat: Boolean = false,
    ) {
        var fadeFrom: Long? = null
            private set
        var fadeFrames = 1
            private set

        /** Starts a fade at [frame] over [frames], unless one already ends the sound sooner. */
        fun fadeFrom(frame: Long, frames: Int) {
            val current = fadeFrom
            if (current != null && current + fadeFrames <= frame + frames) return
            fadeFrom = frame
            fadeFrames = frames
        }
    }

    companion object {
        const val HIT_FADE_SECONDS = 0.02

        /** How quickly a closed hi-hat silences an open one: a hand's or a pedal's stop, quicker than a fade. */
        const val OPEN_HAT_CUT_SECONDS = 0.005
    }
}
