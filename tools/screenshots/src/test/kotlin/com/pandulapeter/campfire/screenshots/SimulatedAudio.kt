/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import com.pandulapeter.campfire.audioSession.AudioSessionHold
import com.pandulapeter.campfire.audioSession.AudioSessionUse
import com.pandulapeter.campfire.audioSession.SharedAudioSession
import com.pandulapeter.campfire.audioSession.SystemAudioSession
import com.pandulapeter.campfire.metronome.api.model.MetronomeStopReason
import com.pandulapeter.campfire.metronome.implementation.AudioOutput
import com.pandulapeter.campfire.metronome.implementation.AudioOutputListener
import com.pandulapeter.campfire.metronome.implementation.AudioOutputStart
import com.pandulapeter.campfire.metronome.implementation.ClickStream
import com.pandulapeter.campfire.tuner.api.model.TunerStopReason
import com.pandulapeter.campfire.tuner.implementation.AudioInput
import com.pandulapeter.campfire.tuner.implementation.AudioInputListener
import com.pandulapeter.campfire.tuner.implementation.AudioInputStart
import com.pandulapeter.campfire.tuner.implementation.ToneOutput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlin.random.Random

/**
 * A device's audio on [main]'s virtual time: the speaker the metronome's engine plays through, the one of the tuner's
 * tones, and the microphone, which take [random] whiles to open, stall, and are refused now and then, all three holding
 * one [SharedAudioSession] as iOS's do. What they are asked to do is recorded, nothing is heard.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class SimulatedAudio(main: VirtualMain, random: Random) {
    private val scheduler = main.scheduler
    private val system = RecordingSystemSession()
    private val session = SharedAudioSession(system)
    private val now get() = scheduler.currentTime

    /** Whether the system's session is taken by anything. */
    val isSessionActive get() = system.isActive

    /** How often an output or the microphone was refused or stalled, after which what plays is not what was asked for. */
    var refusals = 0
        private set
    var stalls = 0
        private set

    /** What was asked of the devices that no caller may ask, which the engines would take for a failure of theirs. */
    val misuses = mutableListOf<String>()

    val speaker = Speaker(random)
    val toneSpeaker = ToneSpeaker(random)
    val microphone = Microphone(random)

    /** The metronome's output: a thread of its own pulls the stream a chunk at a time and keeps some queued ahead. */
    inner class Speaker(private val random: Random) : AudioOutput {

        /** The engine's thread, which opening the device blocks. */
        lateinit var engineThread: LateThread
        private val feeder = CoroutineScope(StandardTestDispatcher(scheduler))
        private var hold: AudioSessionHold? = null
        private var stream: ClickStream? = null
        private var listener: AudioOutputListener? = null
        private var feedJob: Job? = null
        private var startsAt = 0L
        private var stalledUntil = 0L
        private var rendered = 0L

        /** The queued chunks that hold any sound, by the frame each begins at. */
        private val soundingChunks = ArrayDeque<Long>()
        val isOpen get() = stream != null

        /** When a sound was last heard, in virtual time; before the first one, never. */
        var lastHeardAt = NEVER
            private set

        override fun start(isPreview: Boolean, createStream: (sampleRate: Int) -> ClickStream, listener: AudioOutputListener): AudioOutputStart {
            if (isOpen) misuses += "the metronome's output was opened while it was open"
            if (random.nextInt(REFUSED_ONE_IN) == 0) return AudioOutputStart.Refused(MetronomeStopReason.AUDIO_REFUSED).also { refusals++ }
            val hold = session.acquire(if (isPreview) AudioSessionUse.MIXED_PLAYBACK else AudioSessionUse.PLAYBACK)
            stream = createStream(SAMPLE_RATE)
            this.hold = hold
            this.listener = listener
            engineThread.holdUp(random.nextLong(LONGEST_OPENING_MILLIS))
            startsAt = now + random.nextLong(LONGEST_LATENCY_MILLIS)
            rendered = 0
            soundingChunks.clear()
            feedJob = feeder.launch { feed() }
            return AudioOutputStart.Started()
        }

        override fun heardFrame() = ((minOf(now, stallStart ?: now) - startsAt) * SAMPLE_RATE / 1_000).coerceIn(-1, rendered)

        private var stallStart: Long? = null

        override fun stop() {
            feedJob?.cancel()
            stream = null
            listener = null
            stallStart = null
            hold?.let(session::release)
            hold = null
        }

        /** Takes the audio away, as a call or pulled headphones do. */
        fun lose(reason: MetronomeStopReason) = listener?.onLost(reason)

        /** Stops the device's position for [millis], the sound queued with it, as a route that changes does. */
        fun stall(millis: Long) {
            if (!isOpen || stallStart != null) return
            stalls++
            stallStart = now
            stalledUntil = now + millis
        }

        private suspend fun CoroutineScope.feed() {
            val chunk = ShortArray(AudioOutput.chunkFrames(SAMPLE_RATE))
            while (isActive) {
                stallStart?.takeIf { now >= stalledUntil }?.let {
                    startsAt += now - it
                    stallStart = null
                }
                val heard = heardFrame()
                while (soundingChunks.isNotEmpty() && soundingChunks.first() <= heard) {
                    soundingChunks.removeFirst()
                    lastHeardAt = now
                }
                while (rendered < heard + AudioOutput.queuedFrames(SAMPLE_RATE)) {
                    stream?.renderPcm(chunk, chunk.size) ?: return
                    if (chunk.any { it > AUDIBLE || it < -AUDIBLE }) soundingChunks.addLast(rendered)
                    rendered += chunk.size
                }
                delay(CHUNK_MILLIS)
            }
        }
    }

    /** The tuner's tones: one loop until it is stopped. */
    inner class ToneSpeaker(private val random: Random) : ToneOutput {
        lateinit var engineThread: LateThread
        private var hold: AudioSessionHold? = null
        private var onLost: (() -> Unit)? = null
        val isPlaying get() = hold != null

        override fun play(render: (sampleRate: Int) -> ShortArray, onLost: () -> Unit): Boolean {
            stop()
            engineThread.holdUp(random.nextLong(LONGEST_OPENING_MILLIS))
            if (random.nextInt(REFUSED_ONE_IN) == 0) return false.also { refusals++ }
            check(render(SAMPLE_RATE).isNotEmpty()) { "A tone of no samples was played" }
            hold = session.acquire(AudioSessionUse.MIXED_PLAYBACK)
            this.onLost = onLost
            return true
        }

        override fun stop() {
            hold?.let(session::release)
            hold = null
            onLost = null
        }

        fun lose() = onLost?.invoke()
    }

    /** The microphone, which hears nothing and answers a request to open it in its own time. */
    inner class Microphone(private val random: Random) : AudioInput {
        private var hold: AudioSessionHold? = null
        val isOpen get() = hold != null

        override suspend fun start(listener: AudioInputListener): AudioInputStart {
            delay(random.nextLong(LONGEST_OPENING_MILLIS))
            if (isOpen) misuses += "the microphone was opened while it was open"
            if (random.nextInt(REFUSED_ONE_IN) == 0) return AudioInputStart.Refused(TunerStopReason.MICROPHONE_BUSY).also { refusals++ }
            hold = session.acquire(AudioSessionUse.RECORDING)
            return AudioInputStart.Started(SAMPLE_RATE)
        }

        override fun latest(window: FloatArray) = AudioInput.NO_WINDOW

        override fun stop() {
            hold?.let(session::release)
            hold = null
        }
    }

    /** The system's session, taken or not. */
    private inner class RecordingSystemSession : SystemAudioSession {
        var isActive = false
            private set

        override fun activate(use: AudioSessionUse): Boolean {
            isActive = true
            return true
        }

        override fun deactivate() {
            if (!isActive) misuses += "the audio session was given back twice"
            isActive = false
        }
    }

    companion object {
        /** Far in the past of any run, and no overflow away from its present. */
        const val NEVER = -1_000_000L
        private const val SAMPLE_RATE = 8_000
        private const val CHUNK_MILLIS = 20L
        private const val AUDIBLE = 16
        private const val REFUSED_ONE_IN = 40
        private const val LONGEST_OPENING_MILLIS = 250L
        private const val LONGEST_LATENCY_MILLIS = 150L
    }
}
