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
import com.pandulapeter.campfire.metronome.api.model.InstrumentHit
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import kotlin.math.sqrt

/**
 * Turns a pattern's accompaniment into an [AccompanimentLoop], rendering each distinct hit once, with its voice's reverb
 * send ([Reverb.withTail]). A hit's level is a gain, never part of what is rendered, so a loop humanized in loudness or a
 * fader moved renders nothing new; a sound is kept while the loops built since use it, so a changed mix or tempo renders
 * only the hits it changed. Called on the engine's thread only, never the output's, which is why the stream builds its
 * loops where its changes are made.
 */
internal class AccompanimentRenderer(private val sampleRate: Int) {

    private var sounds = HashMap<Pair<InstrumentHit, Int>, RenderedSound>()
    private var nextId = 0

    /** The loop of [pattern]'s accompaniment, null without one. */
    fun loopOf(pattern: MetronomePattern): AccompanimentLoop? {
        val accompaniment = pattern.accompaniment ?: return null
        val beatsPerBar = pattern.timeSignature.beats
        val bars = accompaniment.bars.coerceAtLeast(1)
        val loopTicks = bars.toLong() * beatsPerBar * Accompaniment.TICKS_PER_BEAT
        val used = HashMap<Pair<InstrumentHit, Int>, RenderedSound>()
        val beats = List(bars * beatsPerBar) { mutableListOf<AccompanimentLoop.Hit>() }
        accompaniment.tracks.forEach { track ->
            track.hits.forEach { (tick, hit) ->
                val level = hit.level * track.level
                if (level <= 0f || hit.notes.isEmpty()) return@forEach
                partsOf(hit).forEach { (part, share) ->
                    val key = part.copy(level = 1f) to accompaniment.referencePitch
                    val sound = used.getOrPut(key) { sounds[key] ?: render(key.first, key.second) }
                    // A drum hit of keys the machine does not have renders nothing: kept, so it is not rendered again, but
                    // no hit of the loop, since there is nothing an output could play.
                    if (sound.samples.isEmpty()) return@forEach
                    val position = tick.toLong().mod(loopTicks).toInt()
                    beats[position / Accompaniment.TICKS_PER_BEAT] += AccompanimentLoop.Hit(position % Accompaniment.TICKS_PER_BEAT, sound, level * level * share)
                }
            }
        }
        sounds = used
        return AccompanimentLoop(
            bars = bars,
            countInBars = accompaniment.countInBars.coerceAtLeast(0),
            beatsPerBar = beatsPerBar,
            beats = beats.map { hits -> hits.sortedBy { it.offsetTicks } },
            sounds = used.values.filter { it.samples.isNotEmpty() },
        )
    }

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

    private fun render(hit: InstrumentHit, referencePitch: Int): RenderedSound {
        val dry = InstrumentSynthesizer.render(hit, referencePitch, sampleRate)
        val isDrums = hit.voice == InstrumentVoice.DRUMS
        val keys = hit.notes + hit.partners.filterNotNull()
        return RenderedSound(
            id = nextId++,
            samples = Reverb.withTail(dry, InstrumentSynthesizer.reverbSendOf(hit.voice), sampleRate),
            cutsOpenHat = isDrums && keys.any { it == DrumSynthesizer.CLOSED_HI_HAT || it == DrumSynthesizer.PEDAL_HI_HAT },
            isOpenHat = isDrums && DrumSynthesizer.OPEN_HI_HAT in keys,
        )
    }
}
