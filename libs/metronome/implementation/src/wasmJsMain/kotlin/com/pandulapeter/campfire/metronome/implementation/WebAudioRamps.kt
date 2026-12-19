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
 * on every open one ([isOpenHat]) struck before it, from its own moment. Where [dampAt] is not negative, the gain is
 * damped from it over [dampSeconds]: in a straight line, or where [dampTimeConstant] is not negative along an exponential
 * of that time constant (infinite: held), faded out over the last [fadeSeconds]. An accompaniment ending before that
 * ([ringOutWebBacking]) damps it the same way [liftDelay] seconds after its end, unless that is negative: a sound nothing
 * damps.
 *
 * A hit started late ([LateStart]) starts [offset] seconds into its sound, at `time + offset`, faded in over
 * [fadeInSeconds] (entering mid-waveform would be a step) to the level its damping has reached there, never its full
 * level: its damping is still counted from where [time] puts it.
 */
internal fun playBacking(
    key: String,
    time: Double,
    offset: Double,
    gain: Double,
    cutsOpenHat: Boolean,
    isOpenHat: Boolean,
    cutSeconds: Double,
    dampAt: Double,
    dampSeconds: Double,
    dampTimeConstant: Double,
    liftDelay: Double,
    fadeSeconds: Double = Reverb.TAIL_FADE_SECONDS,
    fadeInSeconds: Double = LATE_FADE_IN_SECONDS,
): Unit = js(
    """{
        var metronome = window.__campfireMetronome;
        if (cutsOpenHat) metronome.backing.forEach(function (other) {
            if (!other.isOpenHat || other.start >= time || other.endsAt <= time) return;
            metronome.rampDown(other, time, cutSeconds);
            other.endsAt = time + cutSeconds;
            try { other.source.stop(time + cutSeconds * 2); } catch (error) {}
        });
        var source = metronome.context.createBufferSource();
        source.buffer = metronome.buffers[key];
        var gainNode = metronome.context.createGain();
        gainNode.gain.value = gain;
        source.connect(gainNode);
        gainNode.connect(metronome.master);
        var hit = { source: source, gain: gainNode, level: gain, start: time, endsAt: time + source.buffer.duration, isOpenHat: isOpenHat, dampAt: -1, dampSeconds: dampSeconds, dampTimeConstant: dampTimeConstant, liftDelay: liftDelay };
        // A damping that would end after the sound does is never scheduled, so the hit's level is not taken to follow it.
        var isDamped = dampAt >= 0 && dampAt + dampSeconds < hit.endsAt;
        if (isDamped) {
            hit.dampAt = dampAt;
            hit.endsAt = dampAt + dampSeconds;
            if (dampTimeConstant >= 0) hit.fadeAt = hit.endsAt - fadeSeconds;
        }
        var startAt = time + offset;
        // Events are ordered by their times, not by the calls: the damping's events before the fade-in's end are left
        // out, the fade-in having brought the gain onto the damping's curve already.
        var enteredAt = offset > 0 ? startAt + fadeInSeconds : time;
        if (offset > 0) {
            gainNode.gain.setValueAtTime(0, startAt);
            gainNode.gain.linearRampToValueAtTime(metronome.levelAt(hit, enteredAt), enteredAt);
            hit.fadeInFrom = startAt;
            hit.fadeInTo = enteredAt;
        }
        if (isDamped) {
            if (dampAt >= enteredAt) gainNode.gain.setValueAtTime(gain, dampAt);
            if (dampTimeConstant < 0) {
                gainNode.gain.linearRampToValueAtTime(0, hit.endsAt);
            } else {
                // The fade-in's set value ends a target curve begun before it; an exponential is memoryless, so one begun
                // where the fade-in ends is the same curve from there.
                if (isFinite(dampTimeConstant) && dampAt >= enteredAt) gainNode.gain.setTargetAtTime(0, dampAt, dampTimeConstant);
                else if (isFinite(dampTimeConstant) && enteredAt < hit.fadeAt) gainNode.gain.setTargetAtTime(0, enteredAt, dampTimeConstant);
                if (hit.fadeAt >= enteredAt) gainNode.gain.setValueAtTime(metronome.levelAt(hit, hit.fadeAt), hit.fadeAt);
                gainNode.gain.linearRampToValueAtTime(0, hit.endsAt);
            }
        }
        metronome.sources.add(source);
        metronome.backing.push(hit);
        source.onended = function () {
            metronome.sources.delete(source);
            metronome.backing = metronome.backing.filter(function (other) { return other !== hit; });
        };
        source.start(startAt, offset);
        // After the start: a source asked to stop before it was started throws, which would end the scheduling loop.
        if (hit.endsAt < time + source.buffer.duration) source.stop(hit.endsAt);
    }"""
)

/**
 * Ends the accompaniment at [time], or at the earliest moment a ramp is sure to reach the audio thread in time if that is
 * later (as [fadeOutWebHits] does): hits that would start after it are stopped before they sound, and those that sound
 * ring out, each damped from there as [playBacking] damps a hit from its own end, the room's tail faded out over its
 * last [fadeSeconds]. A hit already damped by then, cut, or ending sooner by itself is left as it is, and so is a sound
 * nothing damps (a drum), which sounds its own length.
 */
internal fun ringOutWebBacking(time: Double, fadeSeconds: Double = Reverb.TAIL_FADE_SECONDS): Unit = js(
    """{
        var metronome = window.__campfireMetronome;
        var context = metronome.context;
        var at = Math.max(time, context.currentTime + Math.max(context.baseLatency || 0, 0.01) + 256 / context.sampleRate);
        metronome.backing.forEach(function (hit) {
            if (hit.start >= at) {
                try { hit.source.stop(); } catch (error) {}
                return;
            }
            var from = at + hit.liftDelay;
            var end = from + hit.dampSeconds;
            if (hit.liftDelay < 0 || hit.rampTo !== undefined || (hit.dampAt >= 0 && hit.dampAt <= from) || end >= hit.endsAt) return;
            // A hit still fading in (one started late) has a ramp under way, which only a ramp down ends without a step:
            // its room then falls in a straight line too, which a fade-in's few milliseconds make a rare thing to hear.
            if (hit.dampTimeConstant < 0 || (hit.fadeInTo !== undefined && from < hit.fadeInTo)) {
                metronome.rampDown(hit, from, hit.dampSeconds);
            } else {
                hit.gain.gain.cancelScheduledValues(from);
                hit.gain.gain.setValueAtTime(hit.level, from);
                if (isFinite(hit.dampTimeConstant)) hit.gain.gain.setTargetAtTime(0, from, hit.dampTimeConstant);
                hit.dampAt = from;
                hit.fadeAt = end - fadeSeconds;
                hit.gain.gain.setValueAtTime(metronome.levelAt(hit, hit.fadeAt), hit.fadeAt);
                hit.gain.gain.linearRampToValueAtTime(0, end);
            }
            // So that a closed hi-hat after it, and a stop, find where it ends.
            hit.endsAt = end;
            try { hit.source.stop(end); } catch (error) {}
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
        metronome.rampMaster(at, fadeSeconds);
        return at + fadeSeconds;
    }"""
)

/**
 * Brings the session's whole output down over [limitSeconds] from [time] (or the earliest moment, as [fadeOutWebOutput]),
 * for a stop that rings out: called after [ringOutWebBacking], it stops the clicks that would start after it before they
 * sound, leaves those that sound to their own short length, and answers the context's time from which nothing is heard,
 * no sooner than [fadeSeconds] on (a phrase's fade) and no later than the limit.
 */
internal fun ringOutWebOutput(time: Double, limitSeconds: Double, fadeSeconds: Double): Double = js(
    """{
        var metronome = window.__campfireMetronome;
        var context = metronome.context;
        var at = Math.max(time, context.currentTime + Math.max(context.baseLatency || 0, 0.01) + 256 / context.sampleRate);
        var end = at + fadeSeconds;
        metronome.sources.forEach(function (source) {
            if (source.clickStartsAt === undefined) return;
            if (source.clickStartsAt >= at) {
                try { source.stop(); } catch (error) {}
            } else {
                end = Math.max(end, source.clickStartsAt + source.buffer.duration);
            }
        });
        metronome.backing.forEach(function (hit) { end = Math.max(end, hit.endsAt); });
        metronome.rampMaster(at, limitSeconds);
        return Math.min(end, at + limitSeconds);
    }"""
)

private const val LATE_FADE_IN_SECONDS = 0.005

internal fun playVoice(key: String, time: Double, gain: Double): Unit = js(
    """{
        var metronome = window.__campfireMetronome;
        var source = metronome.context.createBufferSource();
        source.buffer = metronome.buffers[key];
        var gainNode = metronome.context.createGain();
        gainNode.gain.value = gain;
        source.connect(gainNode);
        gainNode.connect(metronome.master);
        metronome.sources.add(source);
        source.onended = function () { metronome.sources.delete(source); };
        source.clickStartsAt = time;
        source.start(time);
    }"""
)

internal fun playHit(key: String, time: Double, gain: Double): Unit = js(
    """{
        var metronome = window.__campfireMetronome;
        var source = metronome.context.createBufferSource();
        source.buffer = metronome.buffers[key];
        var gainNode = metronome.context.createGain();
        gainNode.gain.value = gain;
        source.connect(gainNode);
        gainNode.connect(metronome.master);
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
