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

/**
 * Ramps every hit down from a moment a device callback and two render quanta ahead of `currentTime`, which a ramp
 * scheduled at `currentTime` itself can reach the audio thread after, and be applied as a step. The gain holds its level
 * until then, since nothing else ever ramps it.
 */
internal fun fadeOutWebHits(fadeSeconds: Double): Unit = js(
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
 * on every open one ([isOpenHat]) struck before it, from its own moment, and which [fadeOutWebBacking] ramps down. Where
 * [dampAt] is not negative, the gain is damped from it over [dampSeconds]: in a straight line, or where
 * [dampTimeConstant] is not negative along an exponential of that time constant (infinite: held), faded out over the last
 * [fadeSeconds].
 */
internal fun playBacking(
    key: String,
    time: Double,
    gain: Double,
    cutsOpenHat: Boolean,
    isOpenHat: Boolean,
    cutSeconds: Double,
    dampAt: Double,
    dampSeconds: Double,
    dampTimeConstant: Double,
    fadeSeconds: Double = Reverb.TAIL_FADE_SECONDS,
): Unit = js(
    """{
        var metronome = window.__campfireMetronome;
        if (cutsOpenHat) metronome.backing.forEach(function (other) {
            if (!other.isOpenHat || other.start >= time || other.endsAt <= time) return;
            other.gain.gain.cancelScheduledValues(time);
            other.gain.gain.setValueAtTime(metronome.levelAt(other, time), time);
            other.gain.gain.linearRampToValueAtTime(0, time + cutSeconds);
            other.endsAt = time + cutSeconds;
            try { other.source.stop(time + cutSeconds * 2); } catch (error) {}
        });
        var source = metronome.context.createBufferSource();
        source.buffer = metronome.buffers[key];
        var gainNode = metronome.context.createGain();
        gainNode.gain.value = gain;
        source.connect(gainNode);
        gainNode.connect(metronome.master);
        var hit = { source: source, gain: gainNode, level: gain, start: time, endsAt: time + source.buffer.duration, isOpenHat: isOpenHat, dampAt: dampAt, dampSeconds: dampSeconds, dampTimeConstant: dampTimeConstant };
        if (dampAt >= 0 && dampAt + dampSeconds < hit.endsAt) {
            hit.endsAt = dampAt + dampSeconds;
            gainNode.gain.setValueAtTime(gain, dampAt);
            if (dampTimeConstant < 0) {
                gainNode.gain.linearRampToValueAtTime(0, hit.endsAt);
            } else {
                var fadeAt = hit.endsAt - fadeSeconds;
                if (isFinite(dampTimeConstant)) gainNode.gain.setTargetAtTime(0, dampAt, dampTimeConstant);
                gainNode.gain.setValueAtTime(metronome.levelAt(hit, fadeAt), fadeAt);
                gainNode.gain.linearRampToValueAtTime(0, hit.endsAt);
            }
        }
        metronome.sources.add(source);
        metronome.backing.push(hit);
        source.onended = function () {
            metronome.sources.delete(source);
            metronome.backing = metronome.backing.filter(function (other) { return other !== hit; });
        };
        source.start(time);
        // After the start: a source asked to stop before it was started throws, which would end the scheduling loop.
        if (hit.endsAt < time + source.buffer.duration) source.stop(hit.endsAt);
    }"""
)

/**
 * Ramps the accompaniment down from [time], or from the earliest moment a ramp is sure to reach the audio thread in time
 * if that is later (as [fadeOutWebHits] does), stopping hits that would start after it before they sound.
 */
internal fun fadeOutWebBacking(time: Double, fadeSeconds: Double): Unit = js(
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
            hit.gain.gain.setValueAtTime(metronome.levelAt(hit, at), at);
            hit.gain.gain.linearRampToValueAtTime(0, at + fadeSeconds);
            // So that a closed hi-hat after it finds it ended, and does not set its level again.
            hit.endsAt = at + fadeSeconds;
            try { hit.source.stop(at + fadeSeconds * 2); } catch (error) {}
        });
        metronome.backing = metronome.backing.filter(function (hit) { return hit.start < at; });
    }"""
)

/**
 * Ramps the session's whole output to silence from [time], or from the earliest moment a ramp is sure to reach the audio
 * thread in time if that is later (as [fadeOutWebHits] does), and answers the context's time from which it is silent.
 */
internal fun fadeOutWebOutput(time: Double, fadeSeconds: Double): Double = js(
    """{
        var metronome = window.__campfireMetronome;
        var context = metronome.context;
        var at = Math.max(time, context.currentTime + Math.max(context.baseLatency || 0, 0.01) + 256 / context.sampleRate);
        metronome.master.gain.cancelScheduledValues(at);
        metronome.master.gain.setValueAtTime(1, at);
        metronome.master.gain.linearRampToValueAtTime(0, at + fadeSeconds);
        return at + fadeSeconds;
    }"""
)
