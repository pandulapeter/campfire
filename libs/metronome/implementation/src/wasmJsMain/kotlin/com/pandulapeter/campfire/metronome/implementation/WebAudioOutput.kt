/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.campfire.metronome.implementation

import com.pandulapeter.campfire.metronome.api.model.MetronomeAudioIssue
import com.pandulapeter.campfire.metronome.api.model.MetronomeSound
import com.pandulapeter.campfire.metronome.api.model.MetronomeStopReason
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.koin.core.annotation.Single
import kotlin.js.Promise
import kotlin.js.toJsString
import kotlin.math.ceil

/**
 * Web Audio with the usual two clocks: every click due within the next [AudioOutput.QUEUED_SECONDS] is scheduled on
 * the `AudioContext`'s own clock with `AudioBufferSourceNode.start(time)`, and the scheduling is woken every 25 ms by
 * `metronome-timer.js` (in `:app:web`'s resources), a dedicated worker - a hidden tab's own timers are throttled to
 * once a second, a worker's are not, so the click survives a tab switch. A Kotlin lambda cannot be handed to a
 * `js(...)` block, so the wake-ups come back as one promise each, awaited in a loop.
 *
 * A page may only start its audio inside a user gesture, and Compose handles a click after the DOM event that caused
 * it has returned, so a capture-phase listener resumes a suspended context on every press and key (creating it on the
 * first), which happens before Compose sees the tap that starts the click. Until the context runs the click reports
 * [MetronomeAudioIssue.WAITING_FOR_GESTURE]. The listener is only there while the UI reports a screen that can start a
 * click ([setGestureListening]), so that tapping around the rest of the app never opens the audio device, and an idle
 * context is suspended again shortly after the last press.
 *
 * A phrase's hits are handed over whole as the stream takes them, each copied into a buffer of its own and scheduled at
 * its moment, [HIT_LEAD_SECONDS] ahead so that the copying is over before the first is due. Each plays through a gain
 * node of its own, which is what a fade ramps down: the context schedules a hit that far ahead, and only a ramp on its
 * clock can end it without a step.
 *
 * An accompaniment's hits are scheduled the same way, on the context's clock as the stream places them, each beat's as
 * the beat is scheduled (up to a beat beyond the clicks' 100 ms, which only means the context holds them longer). Its
 * sounds are copied into buffers once per session, as its loop is handed over ([SoundSink.prepare]) rather than as the
 * first hit is due, and replayed every time round the loop; a pad's long notes are buffers like any other. Nothing is
 * mixed here, and nothing needs to be: the reverb is in every rendered sound already ([Reverb]). A hit's damping is a
 * ramp on its own gain node, as the mixer's is a multiplication: a straight one over its voice's release, and its room
 * (a buffer of its own) falling exponentially as [Reverb.dampingCurve] does, from [RenderedSound.reverbDampDelayFrames]
 * after the damping, faded out at its cut. A closed hi-hat ramps down the open ones struck before it, from the level a
 * damping has brought the hit to, never back up from its full level, and an ending accompaniment rings out at its
 * frame: the same damping, scheduled then on every hit that sounds ([ringOutWebBacking]).
 *
 * Every sound goes through one gain node of the session's ([openContext]), which a stop ramps to silence (at once,
 * [fadeOutWebOutput], or over the time it lets the accompaniment ring out, [ringOutWebOutput]) before [stop] stops the
 * sources and suspends the context: stopping a source mid-waveform, or suspending the context under one, is a step,
 * heard as a pop.
 */
@Single
internal class WebAudioOutput : AudioOutput {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private var sampleRate = 0
    private var startTime = 0.0
    private var isClockStarted = false

    override fun start(isPreview: Boolean, createStream: (sampleRate: Int) -> ClickStream, listener: AudioOutputListener): AudioOutputStart {
        stop()
        installAudio()
        if (!hasShapingCurve()) SoftClip.webCurve().let { it.forEachIndexed { index, point -> setShapingPoint(index, it.size, point.toDouble()) } }
        if (!openContext()) return AudioOutputStart.Unavailable
        sampleRate = contextSampleRate()
        // Rendering its first loop may throw, and stop() leaves a context it finds no job for open.
        val stream = try {
            createStream(sampleRate)
        } catch (throwable: Throwable) {
            closeContext()
            throw throwable
        }
        val aheadFrames = AudioOutput.queuedFrames(sampleRate).toLong()
        val loadedVoices = mutableSetOf<String>()
        val loadedBacking = mutableSetOf<String>()
        val hitLeadFrames = (HIT_LEAD_SECONDS * sampleRate).toLong()
        val sink = object : SoundSink {
            override fun click(frame: Long, sound: MetronomeSound, voice: ClickVoice, gain: Float) {
                val time = onTimeOf(frame) ?: return
                val key = voiceKey(sound, voice)
                if (loadedVoices.add(key)) loadVoice(key, stream.samplesOf(sound, voice).toSoundSamples())
                playVoice(key, time, gain.toDouble())
            }

            override fun hits(frame: Long, hits: List<RenderedHit>) {
                hits.forEachIndexed { index, hit -> loadVoice(hitKey(index), hit.samples.toSoundSamples()) }
                hits.forEachIndexed { index, hit -> playHit(hitKey(index), timeOf(frame + hit.offsetFrames), hit.gain.toDouble()) }
            }

            override fun fadeOutHits() = fadeOutWebHits(ClickMixer.FADE_SECONDS)

            /** Copies the sounds not copied yet, and lets go of those of no loop any more. */
            override fun prepare(sounds: Collection<RenderedSound>) {
                val kept = sounds.flatMap { listOf(backingKey(it), reverbKey(it)) }.toSet()
                loadedBacking.filter { it !in kept }.forEach { key ->
                    loadedBacking -= key
                    loadedVoices -= key
                    freeVoice(key)
                }
                sounds.forEach(::load)
            }

            override fun accompaniment(frame: Long, sound: RenderedSound, gain: Float, dampFrames: Int?) {
                val start = LateStart.of(startTime + frame.toDouble() / sampleRate, contextTime(), sound, dampFrames, sampleRate) ?: return
                val time = start.time
                load(sound)
                val dampAt = dampFrames?.let { time + it.toDouble() / sampleRate } ?: -1.0
                playBacking(
                    key = backingKey(sound),
                    time = time,
                    offset = start.offset,
                    gain = gain.toDouble(),
                    cutsOpenHat = sound.cutsOpenHat,
                    isOpenHat = sound.isOpenHat,
                    cutSeconds = ClickMixer.OPEN_HAT_CUT_SECONDS,
                    dampAt = dampAt,
                    dampSeconds = sound.releaseFrames.toDouble() / sampleRate,
                    dampTimeConstant = -1.0,
                    liftDelay = if (sound.isDamped) 0.0 else -1.0,
                )
                if (sound.reverb == null) return
                playBacking(
                    key = reverbKey(sound),
                    time = time,
                    offset = start.offset,
                    gain = gain.toDouble(),
                    cutsOpenHat = false,
                    isOpenHat = false,
                    cutSeconds = 0.0,
                    dampAt = if (dampAt < 0) dampAt else dampAt + sound.reverbDampDelayFrames.toDouble() / sampleRate,
                    dampSeconds = Reverb.TAIL_SECONDS,
                    dampTimeConstant = Reverb.timeConstantSecondsOf(sound.reverbDecayDbPerSecond),
                    liftDelay = sound.reverbDampDelayFrames.toDouble() / sampleRate,
                )
            }

            private fun load(sound: RenderedSound) {
                val key = backingKey(sound)
                if (loadedVoices.add(key)) loadVoice(key, sound.samples)
                loadedBacking += key
                val reverb = sound.reverb ?: return
                if (loadedVoices.add(reverbKey(sound))) loadVoice(reverbKey(sound), reverb)
                loadedBacking += reverbKey(sound)
            }

            override fun ringOutAccompaniment(frame: Long) = ringOutWebBacking(startTime + frame.toDouble() / sampleRate)

            override fun fadeOutAll(frame: Long): Long {
                val silentAt = fadeOutWebOutput(startTime + frame.toDouble() / sampleRate, ClickMixer.FADE_SECONDS)
                return ceil((silentAt - startTime) * sampleRate).toLong()
            }

            override fun ringOutAll(frame: Long, limitFrames: Int): Long {
                val time = startTime + frame.toDouble() / sampleRate
                fadeOutWebHits(ClickMixer.FADE_SECONDS)
                ringOutWebBacking(time)
                val silentAt = ringOutWebOutput(time, limitFrames.toDouble() / sampleRate, ClickMixer.FADE_SECONDS)
                return ceil((silentAt - startTime) * sampleRate).toLong()
            }
        }
        // The clock starts at the first schedule, after the first loop is rendered and copied (which takes a while for a
        // long one) and after whatever the page runs before the job's first turn (the frame reacting to the start), and a
        // little later than that, so that the first click is not scheduled in the past by the time it reaches the audio
        // thread.
        isClockStarted = false
        stream.prepare(sink)
        var isRunning = isContextRunning()
        var isLost = false
        // The context's clock runs on without this job: a failure left unsaid would be a click that plays on in silence.
        job = scope.launch(CoroutineExceptionHandler { _, _ -> listener.onLost(MetronomeStopReason.OUTPUT_FAILED) }) {
            while (isActive) {
                stream.schedule(
                    clock = {
                        if (!isClockStarted) {
                            startTime = contextTime() + START_DELAY_SECONDS
                            isClockStarted = true
                        }
                        AudioClock.framesSince(contextTime(), startTime, sampleRate)
                    },
                    aheadFrames = aheadFrames,
                    hitLeadFrames = hitLeadFrames,
                    sink = sink,
                )
                val running = isContextRunning()
                when {
                    isLost -> Unit
                    // Not running after it ran is the browser taking the audio (Safari's interruption for a call, Siri,
                    // or another app), which would give it back by itself: a click never comes back on its own.
                    !running && hasSessionRun() -> {
                        isLost = true
                        listener.onLost(MetronomeStopReason.AUDIO_INTERRUPTED)
                    }

                    running != isRunning -> {
                        isRunning = running
                        listener.onAudioIssueChanged(if (running) null else MetronomeAudioIssue.WAITING_FOR_GESTURE)
                    }
                }
                awaitTimerTick().await<JsAny?>()
            }
        }
        return AudioOutputStart.Started(if (isRunning) null else MetronomeAudioIssue.WAITING_FOR_GESTURE)
    }

    override fun heardFrame() = if (job == null || !isClockStarted) -1L else AudioClock.framesSince(contextTime() - contextOutputLatency(), startTime, sampleRate)

    override fun stop() {
        job?.cancel() ?: return
        job = null
        isClockStarted = false
        closeContext()
    }

    /** Disarming leaves a playing click's context alone: the listener only ever resumes, and a stop suspends as before. */
    override fun setGestureListening(isEnabled: Boolean) {
        installAudio()
        if (isEnabled) armGestures() else disarmGestures()
    }

    private fun voiceKey(sound: MetronomeSound, voice: ClickVoice) = "${sound.id}-${voice.name}"

    /** A phrase's hits take the same keys as the last one's, whose sources hold their own buffers once started. */
    private fun hitKey(index: Int) = "hit-$index"

    /** An accompaniment's sound keeps its key for the session, its stream's id being one per distinct sound. */
    private fun backingKey(sound: RenderedSound) = "backing-${sound.id}"

    private fun reverbKey(sound: RenderedSound) = "backing-${sound.id}-reverb"

    private fun timeOf(frame: Long) = maxOf(startTime + frame.toDouble() / sampleRate, contextTime())

    /**
     * When a click due at [frame] is to be played, or null where it is more than [LateStart.LATE_SECONDS] past (the tab
     * stalled): played late, every one missed would sound at once, a burst out of time, so it is left out.
     */
    private fun onTimeOf(frame: Long): Double? {
        val time = startTime + frame.toDouble() / sampleRate
        val now = contextTime()
        return if (time < now - LateStart.LATE_SECONDS) null else maxOf(time, now)
    }

    private companion object {
        const val START_DELAY_SECONDS = 0.05
        const val HIT_LEAD_SECONDS = 0.05
    }
}

internal fun installAudio(): Unit = js(
    """{
        if (window.__campfireMetronome) return;
        var metronome = window.__campfireMetronome = { context: null, master: null, buffers: {}, sources: new Set(), hits: [], backing: [], isActive: false, timer: null, waiting: null, idleTimeout: 0, onGesture: null, isArmed: false };
        var AudioContextType = window.AudioContext || window.webkitAudioContext;
        // The later of a time and the earliest moment a ramp scheduled now is sure to reach the audio thread in time: a
        // device callback and two render quanta ahead of currentTime, since a ramp scheduled at currentTime itself can reach
        // it after that moment, and be applied as a step. Every fade and ring-out starts from here.
        metronome.earliestRamp = function (time) {
            var context = metronome.context;
            return Math.max(time, context.currentTime + Math.max(context.baseLatency || 0, 0.01) + 256 / context.sampleRate);
        };
        // The level a backing hit's gain is at at a time, which a cut or a fade ramps down from: setting its full level
        // there would raise a sound already dying away. That is the last ramp down's line where one was scheduled, else
        // the damping's (a straight line, or the room's exponential and the straight line it is faded out along), or the
        // fade-in of a hit started late, up to the damping's level where it ends.
        metronome.levelAt = function (hit, time) {
            if (hit.rampTo !== undefined && time > hit.rampFrom) {
                return time >= hit.rampTo ? 0 : hit.rampLevel * (1 - (time - hit.rampFrom) / (hit.rampTo - hit.rampFrom));
            }
            if (hit.fadeInTo !== undefined && time < hit.fadeInTo) {
                if (time <= hit.fadeInFrom) return 0;
                return metronome.levelAt(hit, hit.fadeInTo) * (time - hit.fadeInFrom) / (hit.fadeInTo - hit.fadeInFrom);
            }
            if (!(hit.dampAt >= 0) || time <= hit.dampAt) return hit.level;
            var dampEnd = hit.dampAt + hit.dampSeconds;
            if (time >= dampEnd) return 0;
            if (hit.dampTimeConstant < 0) return hit.level * (1 - (time - hit.dampAt) / hit.dampSeconds);
            var exponential = function (at) { return hit.level * Math.exp(-(at - hit.dampAt) / hit.dampTimeConstant); };
            if (hit.fadeAt !== undefined && time > hit.fadeAt) return exponential(hit.fadeAt) * (dampEnd - time) / (dampEnd - hit.fadeAt);
            return exponential(time);
        };
        // Ramps a backing hit's gain to zero over the given seconds from a time, continuing the curve up to it. Cancelling
        // from that time removes a straight ramp ending after it, and the gain would hold the level before that ramp (its
        // full level, or where the ramp began) up to the time and then step: so where the time falls inside a straight
        // segment (the damping's, the room's fade, an earlier ramp down) the segment is ended there with a ramp of its own.
        // Decided from the times kept on the hit, since an earlier ramp down leaves a ramp, not a set value, before it.
        metronome.rampDown = function (hit, at, seconds) {
            var level = metronome.levelAt(hit, at);
            var isInsideRamp;
            if (hit.rampTo !== undefined && at > hit.rampFrom) {
                isInsideRamp = at < hit.rampTo;
            } else {
                var dampEnd = hit.dampAt + hit.dampSeconds;
                var isInsideFadeIn = hit.fadeInTo !== undefined && at > hit.fadeInFrom && at < hit.fadeInTo;
                isInsideRamp = isInsideFadeIn || (hit.dampAt >= 0 && at > hit.dampAt && at < dampEnd && (hit.dampTimeConstant < 0 || (hit.fadeAt !== undefined && at > hit.fadeAt)));
            }
            hit.gain.gain.cancelScheduledValues(at);
            if (isInsideRamp) hit.gain.gain.linearRampToValueAtTime(level, at); else hit.gain.gain.setValueAtTime(level, at);
            hit.gain.gain.linearRampToValueAtTime(0, at + seconds);
            hit.rampFrom = at;
            hit.rampLevel = level;
            hit.rampTo = at + seconds;
        };
        // Ramps the session's master gain to zero over the given seconds from a time. A ramp taking over from one under way
        // (a fade ending a ringing out) goes on from the level that one has reached, never back up from the full level.
        metronome.rampMaster = function (at, seconds) {
            var master = metronome.master;
            var isRamping = master.rampTo !== undefined && at > master.rampFrom;
            var level = isRamping ? master.rampLevel * Math.max(0, 1 - (at - master.rampFrom) / (master.rampTo - master.rampFrom)) : 1;
            master.gain.cancelScheduledValues(at);
            if (isRamping && at < master.rampTo) master.gain.linearRampToValueAtTime(level, at); else master.gain.setValueAtTime(level, at);
            master.gain.linearRampToValueAtTime(0, at + seconds);
            master.rampFrom = at;
            master.rampLevel = level;
            master.rampTo = at + seconds;
        };
        // Marks the session whose master gain node is the given one as having run, a late answer of an earlier one's
        // resume marking nothing.
        metronome.markRun = function (master) {
            return function () { if (master && metronome.master === master) metronome.hasRun = true; };
        };
        metronome.onGesture = function () {
            if (!AudioContextType) return;
            try {
                if (!metronome.context) metronome.context = new AudioContextType({ latencyHint: 'playback' });
                if (metronome.context.state !== 'running') metronome.context.resume().then(metronome.isActive ? metronome.markRun(metronome.master) : function () {}).catch(function () {});
            } catch (error) {
                return;
            }
            clearTimeout(metronome.idleTimeout);
            metronome.idleTimeout = setTimeout(function () {
                if (!metronome.isActive && metronome.context && metronome.context.state === 'running') metronome.context.suspend().catch(function () {});
            }, 3000);
        };
    }"""
)

private fun armGestures(): Unit = js(
    """{
        var metronome = window.__campfireMetronome;
        if (metronome.isArmed) return;
        metronome.isArmed = true;
        ['pointerdown', 'pointerup', 'touchend', 'keydown'].forEach(function (type) { window.addEventListener(type, metronome.onGesture, true); });
    }"""
)

private fun disarmGestures(): Unit = js(
    """{
        var metronome = window.__campfireMetronome;
        if (!metronome.isArmed) return;
        metronome.isArmed = false;
        ['pointerdown', 'pointerup', 'touchend', 'keydown'].forEach(function (type) { window.removeEventListener(type, metronome.onGesture, true); });
    }"""
)

private fun openContext(): Boolean = js(
    """{
        var metronome = window.__campfireMetronome;
        var AudioContextType = window.AudioContext || window.webkitAudioContext;
        if (!AudioContextType) return false;
        try {
            if (!metronome.context) metronome.context = new AudioContextType({ latencyHint: 'playback' });
            // Resumed whatever its state reads: Gecko and WebKit only change it once the rendering thread answers, so a
            // suspend the previous session's stop sent a moment ago may still read running here and would win.
            // Control messages run in order, and resuming a running context just resolves.
            var resumed = metronome.context.resume();
        } catch (error) {
            return false;
        }
        metronome.isActive = true;
        if (!metronome.timer) {
            metronome.timer = new Worker(window.campfireVersioned ? window.campfireVersioned('metronome-timer.js') : 'metronome-timer.js');
            metronome.timer.onmessage = function () {
                var waiting = metronome.waiting;
                metronome.waiting = null;
                if (waiting) waiting();
            };
        }
        // A gain of the session's own that everything plays through, so that a stop ramps one node to silence; a fresh
        // one each session, the previous one's ramp having left it at zero. Then the mix's soft knee, after the gain as
        // the mixer's is after its fades, so that nothing clips at the destination.
        metronome.master = metronome.context.createGain();
        metronome.shaper = metronome.context.createWaveShaper();
        metronome.shaper.curve = metronome.shapingCurve;
        metronome.shaper.oversample = 'none';
        metronome.master.connect(metronome.shaper);
        metronome.shaper.connect(metronome.context.destination);
        // The session's context has run once its own resume resolves, after any suspend sent before it, not once its
        // state reads running: that may still be the previous session's, whose stop's suspend lands after it.
        metronome.hasRun = false;
        resumed.then(metronome.markRun(metronome.master)).catch(function () {});
        metronome.timer.postMessage('start');
        return true;
    }"""
)

private fun closeContext(): Unit = js(
    """{
        var metronome = window.__campfireMetronome;
        metronome.isActive = false;
        metronome.sources.forEach(function (source) { try { source.stop(); } catch (error) {} });
        metronome.sources.clear();
        metronome.hits = [];
        metronome.backing = [];
        metronome.buffers = {};
        if (metronome.master) metronome.master.disconnect();
        metronome.master = null;
        if (metronome.shaper) metronome.shaper.disconnect();
        metronome.shaper = null;
        if (metronome.timer) metronome.timer.postMessage('stop');
        var waiting = metronome.waiting;
        metronome.waiting = null;
        if (waiting) waiting();
        if (metronome.context && metronome.context.state === 'running') metronome.context.suspend().catch(function () {});
    }"""
)

private fun awaitTimerTick(): Promise<JsAny?> = js("new Promise(function (resolve) { window.__campfireMetronome.waiting = resolve; })")

private fun contextSampleRate(): Int = js("window.__campfireMetronome.context.sampleRate")

private fun contextTime(): Double = js("window.__campfireMetronome.context.currentTime")

private fun contextOutputLatency(): Double = js("window.__campfireMetronome.context.outputLatency || 0")

private fun isContextRunning(): Boolean = js("window.__campfireMetronome.context.state === 'running'")

private fun hasShapingCurve(): Boolean = js("!!window.__campfireMetronome.shapingCurve")

/** Sets a point of the curve every session's output is shaped by ([SoftClip.webCurve]), once a page. */
private fun setShapingPoint(index: Int, size: Int, point: Double): Unit = js(
    """{
        var metronome = window.__campfireMetronome;
        if (!metronome.pendingCurve) metronome.pendingCurve = new Float32Array(size);
        metronome.pendingCurve[index] = point;
        if (index === size - 1) {
            metronome.shapingCurve = metronome.pendingCurve;
            metronome.pendingCurve = null;
        }
    }"""
)

private fun hasSessionRun(): Boolean = js("window.__campfireMetronome.hasRun === true")

private fun createVoiceBuffer(key: String, length: Int): Unit = js(
    """{
        var context = window.__campfireMetronome.context;
        // A buffer of no samples cannot be made: the call throws, which would end the scheduling silently.
        window.__campfireMetronome.buffers[key] = context.createBuffer(1, Math.max(length, 1), context.sampleRate);
    }"""
)

private fun freeVoice(key: String): Unit = js("{ delete window.__campfireMetronome.buffers[key]; }")

/**
 * Copies a voice into an `AudioBuffer` of the key's. Samples cross the Kotlin/Wasm boundary as text, the one thing that
 * crosses in bulk (one call per sample would be millions for a backing's loop, on the page's only thread), a 16-bit sample a
 * character as it is kept ([toSoundSamples]), [SAMPLE_CHUNK_SIZE] at a time: an unpaired surrogate is carried as it
 * is (tested).
 */
internal fun loadVoice(key: String, samples: ShortArray) {
    createVoiceBuffer(key, samples.size)
    var start = 0
    while (start < samples.size) {
        val end = minOf(start + SAMPLE_CHUNK_SIZE, samples.size)
        val first = start
        val chunk = CharArray(end - first) { (samples[first + it].toInt() and 0xFFFF).toChar() }.concatToString()
        putVoiceChunk(key, first, chunk.toJsString())
        start = end
    }
}

private fun putVoiceChunk(key: String, offset: Int, text: JsString): Unit = js(
    """{
        var channel = window.__campfireMetronome.buffers[key].getChannelData(0);
        for (var i = 0; i < text.length; i++) channel[offset + i] = ((text.charCodeAt(i) << 16) >> 16) / 32767;
    }"""
)

private const val SAMPLE_CHUNK_SIZE = 0x8000
