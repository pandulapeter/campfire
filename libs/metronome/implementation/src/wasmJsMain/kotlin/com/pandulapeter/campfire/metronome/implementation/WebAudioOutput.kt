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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.koin.core.annotation.Single
import kotlin.js.Promise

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
 * mixed here, and nothing needs to be: the reverb is in every rendered sound already ([Reverb]). A closed hi-hat ramps
 * down the open ones struck before it, and an ending accompaniment ramps down at its frame, as a phrase's hits do.
 */
@Single
internal class WebAudioOutput : AudioOutput {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private var sampleRate = 0
    private var startTime = 0.0

    override fun start(isPreview: Boolean, createStream: (sampleRate: Int) -> ClickStream, listener: AudioOutputListener): AudioOutputStart {
        stop()
        installAudio()
        if (!openContext()) return AudioOutputStart.Unavailable
        sampleRate = contextSampleRate()
        // A little later than now, so that the first click is not scheduled in the past by the time it reaches the
        // audio thread.
        startTime = contextTime() + START_DELAY_SECONDS
        val stream = createStream(sampleRate)
        val aheadFrames = AudioOutput.queuedFrames(sampleRate).toLong()
        val loadedVoices = mutableSetOf<String>()
        val hitLeadFrames = (HIT_LEAD_SECONDS * sampleRate).toLong()
        val sink = object : SoundSink {
            override fun click(frame: Long, sound: MetronomeSound, voice: ClickVoice, gain: Float) {
                val key = voiceKey(sound, voice)
                if (loadedVoices.add(key)) loadVoice(key, stream.samplesOf(sound, voice))
                playVoice(key, timeOf(frame), gain.toDouble())
            }

            override fun hits(frame: Long, hits: List<RenderedHit>) {
                hits.forEachIndexed { index, hit -> loadVoice(hitKey(index), hit.samples) }
                hits.forEachIndexed { index, hit -> playHit(hitKey(index), timeOf(frame + hit.offsetFrames), hit.gain.toDouble()) }
            }

            override fun fadeOutHits() = fadeOutWebHits(ClickMixer.HIT_FADE_SECONDS)

            override fun prepare(sounds: Collection<RenderedSound>) = sounds.forEach { sound ->
                val key = backingKey(sound)
                if (loadedVoices.add(key)) loadVoice(key, sound.samples)
            }

            override fun accompaniment(frame: Long, sound: RenderedSound, gain: Float) {
                val key = backingKey(sound)
                if (loadedVoices.add(key)) loadVoice(key, sound.samples)
                playBacking(key, timeOf(frame), gain.toDouble(), sound.cutsOpenHat, sound.isOpenHat, ClickMixer.OPEN_HAT_CUT_SECONDS)
            }

            override fun fadeOutAccompaniment(frame: Long) = fadeOutWebBacking(startTime + frame.toDouble() / sampleRate, ClickMixer.HIT_FADE_SECONDS)
        }
        var isRunning = isContextRunning()
        job = scope.launch {
            while (isActive) {
                val nowFrame = AudioClock.framesSince(contextTime(), startTime, sampleRate)
                stream.schedule(nowFrame = nowFrame, untilFrame = nowFrame + aheadFrames, hitLeadFrames = hitLeadFrames, sink = sink)
                isContextRunning().let { running ->
                    if (running != isRunning) {
                        isRunning = running
                        listener.onAudioIssueChanged(if (running) null else MetronomeAudioIssue.WAITING_FOR_GESTURE)
                    }
                }
                awaitTimerTick().await<JsAny?>()
            }
        }
        return AudioOutputStart.Started(if (isRunning) null else MetronomeAudioIssue.WAITING_FOR_GESTURE)
    }

    override fun heardFrame() = if (job == null) -1L else AudioClock.framesSince(contextTime() - contextOutputLatency(), startTime, sampleRate)

    override fun stop() {
        job?.cancel() ?: return
        job = null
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

    private fun timeOf(frame: Long) = maxOf(startTime + frame.toDouble() / sampleRate, contextTime())

    /**
     * Copies a voice into an `AudioBuffer` a sample at a time: one crossing per sample, done once per voice, is far
     * cheaper than any of the ways of handing a whole array over.
     */
    private fun loadVoice(key: String, samples: FloatArray) {
        createVoiceBuffer(key, samples.size)
        samples.forEachIndexed { index, sample -> setVoiceSample(key, index, sample.toDouble()) }
    }

    private companion object {
        const val START_DELAY_SECONDS = 0.05
        const val HIT_LEAD_SECONDS = 0.05
    }
}

private fun installAudio(): Unit = js(
    """{
        if (window.__campfireMetronome) return;
        var metronome = window.__campfireMetronome = { context: null, buffers: {}, sources: new Set(), hits: [], backing: [], isActive: false, timer: null, waiting: null, idleTimeout: 0, onGesture: null, isArmed: false };
        var AudioContextType = window.AudioContext || window.webkitAudioContext;
        metronome.onGesture = function () {
            if (!AudioContextType) return;
            try {
                if (!metronome.context) metronome.context = new AudioContextType({ latencyHint: 'playback' });
                if (metronome.context.state !== 'running') metronome.context.resume().catch(function () {});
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
            metronome.context.resume().catch(function () {});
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

private fun createVoiceBuffer(key: String, length: Int): Unit = js(
    """{
        var context = window.__campfireMetronome.context;
        window.__campfireMetronome.buffers[key] = context.createBuffer(1, length, context.sampleRate);
    }"""
)

private fun setVoiceSample(key: String, index: Int, sample: Double): Unit = js("{ window.__campfireMetronome.buffers[key].getChannelData(0)[index] = sample; }")

private fun playVoice(key: String, time: Double, gain: Double): Unit = js(
    """{
        var metronome = window.__campfireMetronome;
        var source = metronome.context.createBufferSource();
        source.buffer = metronome.buffers[key];
        var gainNode = metronome.context.createGain();
        gainNode.gain.value = gain;
        source.connect(gainNode);
        gainNode.connect(metronome.context.destination);
        metronome.sources.add(source);
        source.onended = function () { metronome.sources.delete(source); };
        source.start(time);
    }"""
)

private fun playHit(key: String, time: Double, gain: Double): Unit = js(
    """{
        var metronome = window.__campfireMetronome;
        var source = metronome.context.createBufferSource();
        source.buffer = metronome.buffers[key];
        var gainNode = metronome.context.createGain();
        gainNode.gain.value = gain;
        source.connect(gainNode);
        gainNode.connect(metronome.context.destination);
        var hit = { source: source, gain: gainNode, level: gain };
        metronome.sources.add(source);
        metronome.hits.push(hit);
        source.onended = function () {
            metronome.sources.delete(source);
            metronome.hits = metronome.hits.filter(function (other) { return other !== hit; });
        };
        source.start(time);
    }"""
)

/**
 * Ramps every hit down from a moment a device callback and two render quanta ahead of `currentTime`, which a ramp
 * scheduled at `currentTime` itself can reach the audio thread after, and be applied as a step. The gain holds its level
 * until then, since nothing else ever ramps it.
 */
private fun fadeOutWebHits(fadeSeconds: Double): Unit = js(
    """{
        var metronome = window.__campfireMetronome;
        var context = metronome.context;
        var at = context.currentTime + Math.max(context.baseLatency || 0, 0.01) + 256 / context.sampleRate;
        metronome.hits.forEach(function (hit) {
            hit.gain.gain.cancelScheduledValues(at);
            hit.gain.gain.setValueAtTime(hit.level, at);
            hit.gain.gain.linearRampToValueAtTime(0, at + fadeSeconds);
            try { hit.source.stop(at + fadeSeconds * 2); } catch (error) {}
        });
        metronome.hits = [];
    }"""
)

/**
 * Plays an accompaniment's hit at [time] through a gain node of its own, which a closed hi-hat ([cutsOpenHat]) ramps down
 * on every open one ([isOpenHat]) struck before it, from its own moment, and which [fadeOutWebBacking] ramps down.
 */
private fun playBacking(key: String, time: Double, gain: Double, cutsOpenHat: Boolean, isOpenHat: Boolean, cutSeconds: Double): Unit = js(
    """{
        var metronome = window.__campfireMetronome;
        if (cutsOpenHat) metronome.backing.forEach(function (other) {
            if (!other.isOpenHat || other.start >= time || other.endsAt <= time) return;
            other.gain.gain.setValueAtTime(other.level, time);
            other.gain.gain.linearRampToValueAtTime(0, time + cutSeconds);
            other.endsAt = time + cutSeconds;
            try { other.source.stop(time + cutSeconds * 2); } catch (error) {}
        });
        var source = metronome.context.createBufferSource();
        source.buffer = metronome.buffers[key];
        var gainNode = metronome.context.createGain();
        gainNode.gain.value = gain;
        source.connect(gainNode);
        gainNode.connect(metronome.context.destination);
        var hit = { source: source, gain: gainNode, level: gain, start: time, endsAt: time + source.buffer.duration, isOpenHat: isOpenHat };
        metronome.sources.add(source);
        metronome.backing.push(hit);
        source.onended = function () {
            metronome.sources.delete(source);
            metronome.backing = metronome.backing.filter(function (other) { return other !== hit; });
        };
        source.start(time);
    }"""
)

/**
 * Ramps the accompaniment down from [time], or from the earliest moment a ramp is sure to reach the audio thread in time
 * if that is later (as [fadeOutWebHits] does), stopping hits that would start after it before they sound.
 */
private fun fadeOutWebBacking(time: Double, fadeSeconds: Double): Unit = js(
    """{
        var metronome = window.__campfireMetronome;
        var context = metronome.context;
        var at = Math.max(time, context.currentTime + Math.max(context.baseLatency || 0, 0.01) + 256 / context.sampleRate);
        metronome.backing.forEach(function (hit) {
            if (hit.start >= at) {
                try { hit.source.stop(); } catch (error) {}
                return;
            }
            // A hi-hat already cut is left to its cut: setting its level again would bring it back.
            if (hit.endsAt <= at) return;
            hit.gain.gain.cancelScheduledValues(at);
            hit.gain.gain.setValueAtTime(hit.level, at);
            hit.gain.gain.linearRampToValueAtTime(0, at + fadeSeconds);
            try { hit.source.stop(at + fadeSeconds * 2); } catch (error) {}
        });
        metronome.backing = metronome.backing.filter(function (hit) { return hit.start < at; });
    }"""
)
