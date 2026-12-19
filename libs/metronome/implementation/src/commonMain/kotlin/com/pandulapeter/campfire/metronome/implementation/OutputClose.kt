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

import kotlinx.coroutines.delay

/**
 * The end of a session's sound on an [output] that is still to be stopped: its [stream] is told to fall silent as this is
 * built, and [awaitSilence] answers once that silence has been heard, so that the output is never stopped mid-waveform.
 *
 * A stop that has the time rings out ([ClickStream.ringOut], within [ringOutSeconds]); one that has none (null: the audio
 * was taken, or the device is wanted for something else) fades at once ([ClickStream.fadeOut]). Whatever then asks for
 * the output while it still rings [hasten]s it, so nothing ever waits on a tail.
 *
 * A ringing out left to end by itself is given [SILENCE_GUARD_SECONDS] of silence before the output goes: an output's
 * position is where the system took the sound, and a device may still be playing it through processing of its own (a
 * laptop's speakers), which closing the last output cuts off. A tail that ends quietly shows that cut as a pop, which a
 * fade's steep end never did.
 */
internal class OutputClose(
    private val output: AudioOutput,
    private val stream: ClickStream,
    ringOutSeconds: Double?,
) {
    private var isRingingOut = ringOutSeconds != null
    private var millisLeft = CLOSE_TIMEOUT_MILLIS + ((ringOutSeconds ?: 0.0) * 1_000).toLong()
    private val guardFrames = (SILENCE_GUARD_SECONDS * stream.sampleRate).toLong()

    init {
        if (ringOutSeconds == null) stream.fadeOut() else stream.ringOut(ringOutSeconds)
    }

    /** Ends a ringing out in a fade from the next frame rendered: the output is wanted. Nothing where it already fades. */
    fun hasten() {
        if (!isRingingOut) return
        isRingingOut = false
        stream.fadeOut()
        millisLeft = CLOSE_TIMEOUT_MILLIS
    }

    /**
     * Waits until the frame the stream reports itself silent from (the latest reported: a fade's after a ringing out's) has
     * been heard, and the silence guarding a ringing out's end after it, or for [CLOSE_TIMEOUT_MILLIS] past the time the sound takes where the output's position stops moving (a
     * stalled or interrupted device).
     */
    suspend fun awaitSilence() {
        var silentFrom: Long? = null
        while (millisLeft > 0) {
            stream.silentFrames.tryReceive().getOrNull()?.let { silentFrom = it }
            if (silentFrom?.let { output.heardFrame() >= it + if (isRingingOut) guardFrames else 0 } == true) return
            delay(RELEASE_INTERVAL_MILLIS)
            millisLeft -= RELEASE_INTERVAL_MILLIS
        }
    }

    companion object {
        private const val CLOSE_TIMEOUT_MILLIS = 1_000L
        private const val SILENCE_GUARD_SECONDS = 0.5

        /**
         * How long a stop may ring: long enough for the last chord's release and the start of its room to be heard as an
         * ending, short enough that a press still reads as a stop.
         */
        const val STOP_RING_OUT_SECONDS = 0.5

        /** A song that reaches its end has nobody waiting: its last chord's room dies away whole. */
        const val END_RING_OUT_SECONDS = 2.0
    }
}
