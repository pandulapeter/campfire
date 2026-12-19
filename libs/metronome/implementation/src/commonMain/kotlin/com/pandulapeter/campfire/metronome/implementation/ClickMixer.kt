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
 * silence over [FADE_SECONDS] from the frame its fade starts at (never one already rendered, so a fade is never a
 * cut), and one not yet started by then is dropped; the phrase's and the accompaniment's end apart, each being a
 * layer of its own. An accompaniment's hit played for less than it was rendered is damped here, from its own end, over
 * its voice's release, its room dying away as a room does ([RenderedSound.reverbDampDelayFrames]); a damping and a fade
 * multiply, so neither ever raises what the other lowered.
 *
 * An accompaniment that ends rings out rather than fading: every hit that sounds is damped from that frame as from its
 * own end (the hands lift), so a held chord goes over its release and its room dies away, while a drum, which nothing
 * damps, sounds its own length. Every buffer is reused, so a chunk allocates nothing once the voices have been rendered - which
 * matters on Kotlin/Native, where a collection on the feeding thread is a gap in the sound.
 */
internal class ClickMixer(private val sampleRate: Int) {

    private val voices = HashMap<Pair<MetronomeSound, ClickVoice>, FloatArray>()
    private val playing = ArrayList<PlayingSound>()
    private val fadeFrames = (FADE_SECONDS * sampleRate).toInt().coerceAtLeast(1)
    private val cutFrames = (OPEN_HAT_CUT_SECONDS * sampleRate).toInt().coerceAtLeast(1)
    private val roomDampings = HashMap<Double, FloatArray>()
    private var mixBuffer = FloatArray(0)

    /** The frame the next rendered sample is. */
    var position = 0L
        private set

    fun samplesOf(sound: MetronomeSound, voice: ClickVoice) = voices.getOrPut(sound to voice) {
        ClickSynthesizer.render(sound, voice, sampleRate)
    }

    /** Adds a click that starts at [frame], which a click due before [position] is moved up to. */
    fun add(frame: Long, sound: MetronomeSound, voice: ClickVoice, gain: Float) {
        playing += PlayingSound(samplesOf(sound, voice), shorts = null, maxOf(frame, position), gain, Layer.CLICK)
    }

    /** Adds a phrase's hit that starts at [frame], moved up to [position] where it is due before it. */
    fun addHit(frame: Long, samples: FloatArray, gain: Float) {
        playing += PlayingSound(samples, shorts = null, maxOf(frame, position), gain, Layer.PHRASE)
    }

    /**
     * Adds an accompaniment's hit that starts at [frame], moved up to [position] where it is due before it, and damped
     * [dampFrames] after its start where that is not null; a closed hi-hat cuts short every open one struck before it, as
     * a hi-hat closing does.
     */
    fun addAccompaniment(frame: Long, sound: RenderedSound, gain: Float, dampFrames: Int? = null) {
        val start = maxOf(frame, position)
        if (sound.cutsOpenHat) playing.forEach { if (it.isOpenHat && it.startFrame < start) it.fadeFrom(start, cutFrames) }
        val dampFrom = dampFrames?.let { start + it }
        playing += PlayingSound(floats = null, sound.samples, start, gain, Layer.ACCOMPANIMENT, sound.isOpenHat, liftFrames = if (sound.isDamped) sound.releaseFrames else 0).apply {
            if (dampFrom != null) liftAt(dampFrom)
        }
        val reverb = sound.reverb ?: return
        val curve = roomDampings.getOrPut(sound.reverbDecayDbPerSecond) { Reverb.dampingCurve(sampleRate, sound.reverbDecayDbPerSecond) }
        playing += PlayingSound(floats = null, reverb, start, gain, Layer.ACCOMPANIMENT, liftFrames = curve.size, liftDelayFrames = sound.reverbDampDelayFrames, liftCurve = curve).apply {
            if (dampFrom != null) liftAt(dampFrom)
        }
    }

    /**
     * Fades out everything that sounds from the next frame rendered - clicks, a phrase, and an accompaniment with its room -
     * dropping what has not started, and answers the frame from which the mix is silent, which an output closing for a
     * stop plays up to rather than cutting a waveform short.
     */
    fun fadeOutAll(): Long {
        playing.removeAll { it.startFrame >= position }
        playing.forEach { it.fadeFrom(position, fadeFrames) }
        return position + fadeFrames
    }

    /**
     * Ends everything from the next frame rendered as a band stops rather than as a plug is pulled: what has not started is
     * dropped, the accompaniment rings out (its hands lift), a click sounds its own short length, and a phrase fades.
     * The whole is brought down in a straight line over [limitFrames] besides, so that the longest room or cymbal is over
     * by then. Answers the frame from which the mix is silent, which is sooner than the limit where nothing rings that
     * long.
     */
    fun ringOutAll(limitFrames: Int): Long {
        playing.removeAll { it.startFrame >= position }
        var silentFrom = position
        playing.forEach { sound ->
            when (sound.layer) {
                Layer.ACCOMPANIMENT -> sound.liftAt(position)
                Layer.PHRASE -> sound.fadeFrom(position, fadeFrames)
                Layer.CLICK -> Unit
            }
            sound.fadeFrom(position, limitFrames.coerceAtLeast(1))
            silentFrom = maxOf(silentFrom, minOf(sound.startFrame + sound.size, sound.endFrame))
        }
        return silentFrom
    }

    /** Fades out every phrase's hit that sounds from the next frame rendered, and drops those not yet started. */
    fun fadeOutHits() = fadeOut(Layer.PHRASE, position)

    /**
     * Ends the accompaniment at [frame] (or the next frame rendered, if later), whatever else sounds playing on: hits not
     * started by then are dropped, and those that sound ring out.
     */
    fun ringOutAccompaniment(frame: Long) {
        val from = maxOf(frame, position)
        playing.removeAll { it.layer == Layer.ACCOMPANIMENT && it.startFrame >= from }
        playing.forEach { if (it.layer == Layer.ACCOMPANIMENT) it.liftAt(from) }
    }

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
            val count = minOf(frames - firstOutput, sound.size - firstSample)
            if (sound.fadeFrom == null && sound.dampFrom == null) {
                for (index in 0 until count) {
                    mixBuffer[firstOutput + index] += sound.sampleAt(firstSample + index) * sound.gain
                }
            } else {
                // A fade or a damping may start later than this chunk (a cut hi-hat, an accompaniment ending at a bar line,
                // a hit's end), and holds the sound's level until then.
                for (index in 0 until count) {
                    val level = sound.levelAt(position + firstOutput + index)
                    if (level <= 0f) break
                    mixBuffer[firstOutput + index] += sound.sampleAt(firstSample + index) * sound.gain * level
                }
            }
            if (sound.startFrame + sound.size <= end || sound.endFrame <= end) iterator.remove()
        }
        for (index in 0 until frames) {
            output[index] = (SoftClip.of(mixBuffer[index]) * Short.MAX_VALUE).toInt().toShort()
        }
        position = end
    }

    private enum class Layer { CLICK, PHRASE, ACCOMPANIMENT }

    /**
     * A sound mixed from [floats] (a click's, a phrase's hit) or the 16-bit [shorts] of an accompaniment's, one of them set.
     *
     * @param liftFrames How long it takes to fall silent once its hit ends ([liftAt]): a voice's release, or its room's
     *   dying away along [liftCurve], which starts [liftDelayFrames] after the hit's end. Zero for a sound nothing damps.
     */
    private class PlayingSound(
        private val floats: FloatArray?,
        private val shorts: ShortArray?,
        val startFrame: Long,
        val gain: Float,
        val layer: Layer,
        val isOpenHat: Boolean = false,
        private val liftFrames: Int = 0,
        private val liftDelayFrames: Int = 0,
        private val liftCurve: FloatArray? = null,
    ) {
        val size = floats?.size ?: shorts!!.size

        /** Read from the 16-bit samples where it has them, each converted as it is mixed rather than a whole sound per hit. */
        fun sampleAt(index: Int) = if (floats != null) floats[index] else shorts!![index] * SAMPLE_SCALE_INVERSE

        var fadeFrom: Long? = null
            private set
        private var fadeFrames = 1

        /** The level an earlier fade had brought it to where a sooner one took over, which goes on from there. */
        private var fadeLevel = 1f
        var dampFrom: Long? = null
            private set

        /** The frame from which nothing of it is heard any more, by a fade or a damping; past its end if neither. */
        val endFrame
            get() = minOf(fadeFrom?.let { it + fadeFrames } ?: Long.MAX_VALUE, dampFrom?.let { it + liftFrames } ?: Long.MAX_VALUE)

        /**
         * Starts a fade at [frame] over [frames], unless one already ends the sound sooner; one it takes over from goes on
         * from the level that one had reached, never back up from the sound's own.
         */
        fun fadeFrom(frame: Long, frames: Int) {
            val current = fadeFrom
            if (current != null && current + fadeFrames <= frame + frames) return
            fadeLevel = fadeLevelAt(frame)
            fadeFrom = frame
            fadeFrames = frames
        }

        /**
         * Ends its hit at [frame], as the hit's own duration does: damped from there (after [liftDelayFrames]) over
         * [liftFrames], unless it is being damped by then already. Nothing for a sound nothing damps.
         */
        fun liftAt(frame: Long) {
            if (liftFrames == 0) return
            val from = frame + liftDelayFrames
            val current = dampFrom
            if (current != null && current <= from) return
            dampFrom = from
        }

        private fun fadeLevelAt(frame: Long) = fadeLevel * (fadeFrom?.let { (1f - (frame - it).toFloat() / fadeFrames).coerceIn(0f, 1f) } ?: 1f)

        /** Its level at [frame], of its fade and its damping together. */
        fun levelAt(frame: Long): Float {
            val fade = fadeLevelAt(frame)
            val damp = dampFrom?.let { from ->
                val into = frame - from
                val curve = liftCurve
                when {
                    into < 0 -> 1f
                    into >= liftFrames -> 0f
                    curve != null -> curve[into.toInt()]
                    // As the synthesizers release a hit they render to its end.
                    else -> 1f - (into + 1).toFloat() / liftFrames
                }
            } ?: 1f
            return fade * damp
        }
    }

    companion object {
        /** Every fade's length: a phrase's, and that of a stop with no time to ring out, short enough to read as a stop. */
        const val FADE_SECONDS = 0.02

        /** How quickly a closed hi-hat silences an open one: a hand's or a pedal's stop, quicker than a fade. */
        const val OPEN_HAT_CUT_SECONDS = 0.005
    }
}
