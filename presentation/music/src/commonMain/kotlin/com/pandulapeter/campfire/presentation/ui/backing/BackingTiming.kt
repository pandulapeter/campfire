/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.AccompanimentHit
import com.pandulapeter.campfire.metronome.api.model.InstrumentHit
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Places a loop's sounds in ticks and milliseconds: the loop's bars one after another, [bars] saying each one's meter and
 * tempo, a bar taking as many ticks as its own beats, as the engine counts them (`Accompaniment.spans`).
 *
 * Every hit is humanized: moved a little later and made a little softer by a generator seeded with its track and its
 * tick, so the same input gives the same hits on every run and every platform, and an edit elsewhere in the loop leaves
 * a hit's feel as it was. A hit is only ever moved later, never before its step: the engine hands a hit out with the
 * beat its tick falls in, so one moved before its beat would belong to the beat before, missing the first pass round
 * (`AccompanimentHit`). It is moved at most a quarter of its own length, so hits keep their order, and never past the
 * loop's end, where it would wrap to the start.
 */
internal class BackingTiming(private val bars: List<BackingSectionTiming>) {
    private val barStarts = bars.runningFold(0) { start, bar -> start + ticksOfBar(bar) }
    private val loopTicks = barStarts.last()

    /** How long the loop's bar [loopBar] lasts. */
    fun barMillisOf(loopBar: Int) = millisOf(ticksOfBar(bars[loopBar]), bpmOf(loopBar))

    /**
     * The hits of [sound]: one, but an arpeggio's notes one after another, in the order struck, each a string of its own
     * ringing to the sound's end, [ARPEGGIO_GAP_MILLIS] apart, or closer where the roll would last past half the sound.
     */
    fun hitsOf(track: Int, loopBar: Int, sound: BackingSound, notes: List<Int>, partners: List<Int?>, voice: InstrumentVoice): List<AccompanimentHit> {
        if (sound.articulation != BackingSound.Articulation.ARPEGGIO || notes.size < 2) return listOf(hitOf(track, loopBar, sound, notes, partners, voice))
        val barMillis = barMillisOf(loopBar).coerceAtLeast(1)
        val gap = minOf(ARPEGGIO_GAP_MILLIS.toDouble() / barMillis, (sound.end - sound.start) / 2 / notes.size)
        return notes.mapIndexed { index, note ->
            val string = sound.copy(start = sound.start + index * gap)
            hitOf(track, loopBar, string, listOf(note), partners.getOrNull(index)?.let(::listOf).orEmpty(), voice)
        }
    }

    fun hitOf(track: Int, loopBar: Int, sound: BackingSound, notes: List<Int>, partners: List<Int?>, voice: InstrumentVoice): AccompanimentHit {
        val bpm = bpmOf(loopBar)
        val barTicks = ticksOfBar(bars[loopBar])
        val tick = barStarts[loopBar] + (sound.start * barTicks).roundToInt()
        val endTick = barStarts[loopBar] + (sound.end * barTicks).roundToInt()
        val random = Random(track * TRACK_SEED + tick)
        val latestDelay = minOf(ticksOf(maxDelayMillisOf(voice), bpm), (endTick - tick) / 4, loopTicks - 1 - tick).coerceAtLeast(0)
        val delay = (random.nextDouble() * (latestDelay + 1)).toInt().coerceAtMost(latestDelay)
        val level = (levelOf(sound.emphasis) * if (sound.isAccent) ACCENT_GAIN else 1f).coerceAtMost(1f) * (1f - random.nextFloat() * LEVEL_VARIATION)
        val duration = millisOf(endTick - tick - delay, bpm).let {
            when {
                sound.emphasis == BackingSound.Emphasis.MUTED -> minOf(it, MUTED_MILLIS)
                sound.articulation == BackingSound.Articulation.STACCATO -> minOf(it / 2, STACCATO_MILLIS)
                else -> it
            }
        }
        return AccompanimentHit(
            tick = tick + delay,
            hit = InstrumentHit(notes = notes, durationMillis = duration.coerceAtLeast(1), level = level, voice = voice, partners = partners),
        )
    }

    private fun bpmOf(loopBar: Int) = bars[loopBar].bpm.coerceAtLeast(1)

    private fun ticksOfBar(bar: BackingSectionTiming) = bar.timeSignature.beats * Accompaniment.TICKS_PER_BEAT

    private fun millisOf(ticks: Int, bpm: Int) = (ticks.toLong() * MILLIS_PER_MINUTE / (bpm.toLong() * Accompaniment.TICKS_PER_BEAT)).toInt()

    private fun ticksOf(millis: Int, bpm: Int) = (millis.toLong() * bpm * Accompaniment.TICKS_PER_BEAT / MILLIS_PER_MINUTE).toInt()

    private fun maxDelayMillisOf(voice: InstrumentVoice) = if (voice == InstrumentVoice.DRUMS) DRUM_DELAY_MILLIS else DELAY_MILLIS

    private fun levelOf(emphasis: BackingSound.Emphasis) = when (emphasis) {
        BackingSound.Emphasis.NORMAL -> NORMAL_LEVEL
        BackingSound.Emphasis.UP -> UP_LEVEL
        BackingSound.Emphasis.MUTED -> MUTED_LEVEL
        BackingSound.Emphasis.LEGATO -> LEGATO_LEVEL
    }
}

private const val MILLIS_PER_MINUTE = 60_000L
private const val TRACK_SEED = 1_000_003

/** A drum machine is tighter than hands, which a strum's or a bass's few milliseconds late are heard as. */
private const val DRUM_DELAY_MILLIS = 4
private const val DELAY_MILLIS = 10
private const val LEVEL_VARIATION = 0.08f
private const val NORMAL_LEVEL = 0.8f

/** An accent strikes harder than the stroke it marks: a downstroke at full level, as a step's `X` is. */
private const val ACCENT_GAIN = 1.25f

/** An upstroke catches fewer strings, more lightly, than the downstroke before it. */
private const val UP_LEVEL = 0.65f

/** A muted stroke (`x` in a strum row) is the strings struck under a damping hand: a short, soft chuck. */
private const val MUTED_LEVEL = 0.5f
private const val MUTED_MILLIS = 40

/** A staccato stroke is damped soon after it is struck: at half its length, and never later than this. */
private const val STACCATO_MILLIS = 120

/** A rolled chord's strings are heard one by one, slower than a strum's few milliseconds between them. */
private const val ARPEGGIO_GAP_MILLIS = 60

/** A note a tab sounds by the fretting hand alone (a hammer-on, a pull-off, a slide's target) rings softer than one picked. */
private const val LEGATO_LEVEL = 0.55f
