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

import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.AccompanimentSpan
import com.pandulapeter.campfire.metronome.api.model.InstrumentHit
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import kotlinx.coroutines.delay
import kotlinx.coroutines.yield
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * Turns a pattern's accompaniment into an [AccompanimentLoop], rendering each distinct sound once, with its voice's reverb
 * send ([Reverb]). A sound is its voice, notes, partners, and reference pitch: a hit's level is a gain and its duration a
 * damping the output applies ([RenderedSound]), never part of what is rendered, so a loop humanized in loudness, a fader
 * moved, or a tempo stepped renders nothing new. A voice that is damped is rendered for the longest duration the loop asks
 * of it, rounded up to a whole second, so that a tempo step rarely crosses into a longer render, and never past the
 * voice's own ring ([InstrumentSynthesizer.longestRingMillisOf]). A sound is kept while the loops built since use it, a
 * muted track's included, so a changed mix renders only the hits it changed and unmuting renders nothing. Called on the
 * engine's thread only, never the output's, which is why the stream builds its loops where its changes are made.
 *
 * @param timeSource What a render's slices ([loopOfInSteps]) are measured by: a test's virtual time.
 */
internal open class AccompanimentRenderer(
    val sampleRate: Int,
    private val timeSource: TimeSource = TimeSource.Monotonic,
) {

    private var sounds = HashMap<SoundKey, RenderedSound>()
    private var nextId = 0

    /** The loop of [pattern]'s accompaniment, null without one, its sounds rendered at once. Open for a test's renderer that fails. */
    open fun loopOf(pattern: MetronomePattern): AccompanimentLoop? {
        val plan = planOf(pattern) ?: return null
        missingSoundsOf(plan).forEach { (key, holdMillis) -> sounds[key] = render(key, holdMillis) }
        return assemble(plan)
    }

    /**
     * [loopOf], its sounds rendered one at a time, letting the engine's thread go after each, so that a playing loop's
     * output, the engine's other calls, and on the web the page itself go on while a change renders. Each sound is kept
     * as soon as it is rendered, so that a render abandoned because [isCurrent] no longer holds (a newer change, a stop)
     * answers null but leaves its sounds to the next one. Open for a test's renderer that fails.
     *
     * After each sound it yields, which runs the engine's queued calls; once [RENDER_SLICE] has passed it suspends with
     * a delay instead, since on wasmJs a `yield()` rarely returns to the page's event loop (its dispatcher runs a batch
     * of queued tasks in one macrotask, the engine's confined view another batch per dispatch), while a delay resumes
     * from a timer of its own, after which the browser may draw and the web output schedule its next beats.
     */
    open suspend fun loopOfInSteps(pattern: MetronomePattern, isCurrent: () -> Boolean): AccompanimentLoop? {
        val plan = planOf(pattern) ?: return null
        var sliceStart = timeSource.markNow()
        missingSoundsOf(plan).forEach { (key, holdMillis) ->
            if (!isCurrent()) return null
            sounds[key] = render(key, holdMillis)
            if (sliceStart.elapsedNow() >= RENDER_SLICE) {
                delay(1)
                sliceStart = timeSource.markNow()
            } else {
                yield()
            }
        }
        // The last sound's yield may have run a newer change: assembling then would trim the cache to this plan's sounds.
        if (!isCurrent()) return null
        return assemble(plan)
    }

    /** Where [pattern]'s hits go and how long each sound is held, nothing rendered yet; null without an accompaniment. */
    private fun planOf(pattern: MetronomePattern): Plan? {
        val accompaniment = pattern.accompaniment ?: return null
        val bars = accompaniment.bars.coerceAtLeast(1)
        val spans = spansOf(pattern, bars)
        val loopBeats = AccompanimentLoop.barStartsOf(spans, bars).last()
        val loopTicks = loopBeats.toLong() * Accompaniment.TICKS_PER_BEAT
        val plan = Plan(accompaniment, bars, spans, loopBeats)
        accompaniment.tracks.forEach { track ->
            track.hits.forEach { (tick, hit) ->
                val level = hit.level * track.level
                if (hit.notes.isEmpty()) return@forEach
                partsOf(hit).forEach { (part, share) ->
                    val key = SoundKey(part.voice, part.notes, part.partners, accompaniment.referencePitch)
                    if (level <= 0f) {
                        plan.muted += key
                    } else {
                        plan.longestMillis[key] = maxOf(plan.longestMillis[key] ?: 0, part.durationMillis)
                        plan.placements += Placement(tick.toLong().mod(loopTicks).toInt(), key, level * level * share, part.durationMillis)
                    }
                }
            }
        }
        return plan
    }

    /** The sounds of [plan] not cached at the length it holds them for, with that length. */
    private fun missingSoundsOf(plan: Plan) = plan.longestMillis.mapNotNull { (key, millis) ->
        val holdMillis = holdMillisOf(key.voice, millis)
        val cached = sounds[key]
        if (cached != null && cached.holdFrames >= framesOf(holdMillis)) null else key to holdMillis
    }

    /** The loop of [plan], every sound it plays rendered; the cache is trimmed to the sounds it uses. */
    private fun assemble(plan: Plan): AccompanimentLoop {
        val used = HashMap<SoundKey, RenderedSound>()
        plan.longestMillis.keys.forEach { key -> used[key] = sounds.getValue(key) }
        plan.muted.forEach { key -> if (key !in used) sounds[key]?.let { used[key] = it } }
        val beats = List(plan.loopBeats) { mutableListOf<AccompanimentLoop.Hit>() }
        plan.placements.forEach { placement ->
            val sound = used.getValue(placement.key)
            // A drum hit of keys the machine does not have renders nothing: kept, so it is not rendered again, but no hit
            // of the loop, since there is nothing an output could play.
            if (sound.samples.isEmpty()) return@forEach
            beats[placement.position / Accompaniment.TICKS_PER_BEAT] += AccompanimentLoop.Hit(
                offsetTicks = placement.position % Accompaniment.TICKS_PER_BEAT,
                sound = sound,
                gain = placement.gain,
                dampFrames = sound.dampFrameOf(framesOf(placement.durationMillis)),
            )
        }
        sounds = used
        val accompaniment = plan.accompaniment
        return AccompanimentLoop(
            bars = plan.bars,
            countInBars = accompaniment.countInBars.coerceAtLeast(0),
            spans = plan.spans,
            beats = beats.map { hits -> hits.sortedBy { it.offsetTicks } },
            sounds = used.values.filter { it.samples.isNotEmpty() },
            shortBars = accompaniment.shortBars,
            pickupBars = accompaniment.pickupBars,
            startBar = accompaniment.startBar.mod(plan.bars),
            isPlayedOnce = accompaniment.isPlayedOnce,
        )
    }

    /**
     * The tempo and meter map of [pattern]'s loop of [bars]: its accompaniment's spans within the loop, one per bar (the
     * last named wins), their tempos coerced, after the pattern's own timing at bar zero where no span starts there.
     */
    private fun spansOf(pattern: MetronomePattern, bars: Int): List<AccompanimentSpan> {
        val named = pattern.accompaniment?.spans.orEmpty()
            .filter { it.firstBar in 0 until bars }
            .associateBy { it.firstBar }
            .values
            .map { it.copy(bpm = MetronomePattern.coerceBpm(it.bpm)) }
        val first = AccompanimentSpan(firstBar = 0, timeSignature = pattern.timeSignature, bpm = pattern.bpm)
        return (if (named.any { it.firstBar == 0 }) named else named + first).sortedBy { it.firstBar }
    }

    private fun holdMillisOf(voice: InstrumentVoice, longestMillis: Int) =
        (((longestMillis.coerceAtLeast(1) + 999) / 1_000) * 1_000).coerceAtMost(InstrumentSynthesizer.longestRingMillisOf(voice))

    private fun framesOf(millis: Int) = (millis.coerceAtLeast(0).toLong() * sampleRate / 1_000.0).roundToInt()

    /**
     * The sounds a hit is played as, each with the share of the hit's gain it keeps: itself, but for a drum hit striking
     * the open hi-hat with other drums, whose open hat is a sound of its own, so that a closed hi-hat cuts only the hat,
     * not the kick or the snare struck with it. The drums of a hit share its peak ([DrumSynthesizer.render]), so each part
     * keeps the loudness it had in the whole.
     */
    private fun partsOf(hit: InstrumentHit): List<Pair<InstrumentHit, Float>> {
        if (hit.voice != InstrumentVoice.DRUMS) return listOf(hit to 1f)
        val keys = hit.notes + hit.partners.filterNotNull()
        val others = keys.filter { it != DrumSynthesizer.OPEN_HI_HAT }
        if (others.size == keys.size || DrumSynthesizer.drumCountOf(others) == 0) return listOf(hit to 1f)
        val drums = DrumSynthesizer.drumCountOf(keys).toFloat()
        return listOf(
            hit.copy(notes = others, partners = emptyList()) to sqrt(DrumSynthesizer.drumCountOf(others) / drums),
            hit.copy(notes = listOf(DrumSynthesizer.OPEN_HI_HAT), partners = emptyList()) to sqrt(1 / drums),
        )
    }

    private fun render(key: SoundKey, holdMillis: Int): RenderedSound {
        val dry = InstrumentSynthesizer.render(InstrumentHit(key.notes, holdMillis, voice = key.voice, partners = key.partners), key.referencePitch, sampleRate)
        val send = InstrumentSynthesizer.reverbSendOf(key.voice)
        if (key.voice == InstrumentVoice.DRUMS) {
            val keys = key.notes + key.partners.filterNotNull()
            return RenderedSound(
                id = nextId++,
                samples = Reverb.withTail(dry, send, sampleRate).toSoundSamples(),
                cutsOpenHat = keys.any { it == DrumSynthesizer.CLOSED_HI_HAT || it == DrumSynthesizer.PEDAL_HI_HAT },
                isOpenHat = DrumSynthesizer.OPEN_HI_HAT in keys,
            )
        }
        return RenderedSound(
            id = nextId++,
            samples = dry.toSoundSamples(),
            reverb = Reverb.tailOf(dry, send, sampleRate)?.toSoundSamples(),
            holdFrames = framesOf(holdMillis),
            releaseFrames = (InstrumentSynthesizer.releaseSecondsOf(key.voice) * sampleRate).roundToInt().coerceAtLeast(1),
            reverbDecayDbPerSecond = Reverb.decayDbPerSecondOf(InstrumentSynthesizer.ringDecayDbPerSecondOf(key.voice)),
        )
    }

    /** What a sound is rendered from: everything of a hit but its level and its duration. */
    private data class SoundKey(
        val voice: InstrumentVoice,
        val notes: List<Int>,
        val partners: List<Int?>,
        val referencePitch: Int,
    )

    /** A loop before its sounds are rendered: its hits, and the longest each sound is held for. */
    private class Plan(
        val accompaniment: Accompaniment,
        val bars: Int,
        val spans: List<AccompanimentSpan>,
        val loopBeats: Int,
    ) {
        val placements = mutableListOf<Placement>()
        val longestMillis = HashMap<SoundKey, Int>()
        val muted = HashSet<SoundKey>()
    }

    /** A hit of the loop before its sound is rendered, at [position] ticks into the loop. */
    private class Placement(
        val position: Int,
        val key: SoundKey,
        val gain: Float,
        val durationMillis: Int,
    )

    private companion object {
        val RENDER_SLICE = 8.milliseconds
    }
}
