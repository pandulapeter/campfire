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
 * An output that plays nothing and records what the engine asks of it, its [heardFrame] set by the test, or answered by
 * [clock] where a test runs the position on virtual time.
 */
internal class FakeAudioOutput(var result: AudioOutputStart = AudioOutputStart.Started()) : AudioOutput {

    val starts = mutableListOf<Boolean>()
    var stopCount = 0
        private set
    var stream: ClickStream? = null
        private set
    var listener: AudioOutputListener? = null
        private set
    var heardFrame = -1L
    var clock: (() -> Long)? = null
    var heardFrameCalls = 0
        private set

    override fun start(isPreview: Boolean, createStream: (sampleRate: Int) -> ClickStream, listener: AudioOutputListener): AudioOutputStart {
        starts += isPreview
        stream = createStream(SAMPLE_RATE)
        this.listener = listener
        return result
    }

    override fun heardFrame(): Long {
        heardFrameCalls++
        return clock?.invoke() ?: heardFrame
    }

    override fun stop() {
        stopCount++
    }

    /** Renders the next [frames] of the stream a chunk at a time, as a feeding thread does, and answers them. */
    fun render(frames: Int): ShortArray {
        val samples = ShortArray(frames)
        val chunk = ShortArray(AudioOutput.chunkFrames(SAMPLE_RATE))
        var rendered = 0
        while (rendered < frames) {
            val count = minOf(chunk.size, frames - rendered)
            stream!!.renderPcm(chunk, count)
            chunk.copyInto(samples, destinationOffset = rendered, endIndex = count)
            rendered += count
        }
        return samples
    }

    /** Pulls a chunk, which takes a stop's fade, and has everything pulled heard, so that a closing output may close. */
    fun playOut() {
        render(AudioOutput.chunkFrames(SAMPLE_RATE))
        heardFrame = Long.MAX_VALUE
    }

    companion object {
        const val SAMPLE_RATE = 48_000
    }
}
