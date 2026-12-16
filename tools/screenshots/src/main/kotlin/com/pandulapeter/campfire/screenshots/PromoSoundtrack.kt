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

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.model.TabTuning
import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.AccompanimentHit
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.implementation.ClickStream
import com.pandulapeter.campfire.presentation.ui.backing.BackingSource
import com.pandulapeter.campfire.presentation.ui.backing.backingLoopOf
import java.io.ByteArrayInputStream
import java.io.File
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import kotlin.random.Random

/**
 * Writes the music of the promotional video into [output]: the [song], a ChordPro file with its own backing styles, as the
 * app itself arranges and synthesizes it, a WAV file for each instrument so that the video's mix can place them. Beside
 * them a second take of each strummed or picked instrument (`guitar-2.wav`, [secondTake]), as a record doubles them, and
 * the tune once more on a mandolin (`lead-2.wav`) and an octave up on bells (`lead-3.wav`). An instrument the video brings
 * in after the first bar ([PROMO_ENTRANCES]) plays nothing before it ([enteringAt]). Every file starts on the video's
 * first frame and is as long as the song.
 */
internal suspend fun renderPromoSoundtrack(song: File, output: File) {
    val text = song.readText()
    val loop = checkNotNull(backingLoopOf(source = BackingSource(text = text, tabs = guitarist), storedShapes = emptyMap(), referencePitch = 440)) {
        "The promo video's song plays no chord."
    }
    val accompaniment = loop.accompaniment
    val span = checkNotNull(accompaniment.spanAt(0)) { "The promo video's song has no tempo." }
    val click = MetronomePattern(bpm = span.bpm, timeSignature = span.timeSignature)
    println("The promo video's music is ${accompaniment.bars} bars long")
    output.deleteRecursively()
    output.mkdirs()
    fun write(name: String, part: Accompaniment) =
        writeWav(File(output, "$name.wav"), samplesOf(click.copy(accompaniment = part.copy(isPlayedOnce = true), isClickSounding = false), bars = accompaniment.bars))
    accompaniment.tracks.indices.groupBy { loop.instruments[it]?.id ?: LEAD }.forEach { (name, tracks) ->
        val stem = accompaniment.copy(tracks = accompaniment.tracks.mapIndexed { index, track -> track.copy(level = if (index in tracks) 1f else 0f) })
        val part = PROMO_ENTRANCES.firstOrNull { it.instrument == name }?.let { stem.enteringAt(it.bar) } ?: stem
        write(name, part)
        if (name in DOUBLED) write("$name-2", part.secondTake(voice = null))
        if (name == LEAD) {
            write("$name-2", stem.secondTake(voice = InstrumentVoice.MANDOLIN))
            write("$name-3", stem.secondTake(voice = InstrumentVoice.VIBRAPHONE, octaves = 1))
        }
    }
}

/**
 * The part from the loop's [bar] on, its player coming in gently: the first stroke is the first thing heard of it, with
 * nothing of a bar before ringing into it, and the first bar grows to the part's own level. A stroke felt a little ahead
 * of the bar line is the bar's.
 */
private fun Accompaniment.enteringAt(bar: Int): Accompaniment {
    val barTicks = checkNotNull(spanAt(0)).timeSignature.beats * Accompaniment.TICKS_PER_BEAT
    val start = bar * barTicks - Accompaniment.TICKS_PER_BEAT / 4
    return copy(
        tracks = tracks.map { track ->
            track.copy(
                hits = track.hits.filter { it.tick >= start }.map { (tick, hit) ->
                    val grown = ((tick - start) / barTicks.toFloat()).coerceAtMost(1f)
                    AccompanimentHit(tick = tick, hit = hit.copy(level = hit.level * (ENTRANCE_LEVEL + (1f - ENTRANCE_LEVEL) * grown)))
                },
            )
        },
    )
}

/**
 * The part played again by somebody else, or on [voice] and [octaves] up: every hit a few milliseconds later than the first take's and a
 * little softer, differently each time, on an instrument tuned a hair sharper, so that the two heard left and right are
 * wide rather than one sound twice.
 */
private fun Accompaniment.secondTake(voice: InstrumentVoice?, octaves: Int = 0): Accompaniment {
    val random = Random(SECOND_TAKE_SEED)
    return copy(
        referencePitch = referencePitch + 1,
        tracks = tracks.map { track ->
            track.copy(
                hits = track.hits.map { (tick, hit) ->
                    AccompanimentHit(
                        tick = tick + random.nextInt(SECOND_TAKE_TICKS),
                        hit = hit.copy(
                            notes = hit.notes.map { it + octaves * 12 },
                            level = hit.level * (0.86f + 0.14f * random.nextFloat()),
                            voice = voice ?: hit.voice,
                            partners = if (voice == InstrumentVoice.MANDOLIN) hit.notes else hit.partners,
                        ),
                    )
                },
            )
        },
    )
}

private fun samplesOf(pattern: MetronomePattern, bars: Int): ShortArray {
    val stream = ClickStream(SAMPLE_RATE, pattern)
    val samples = ShortArray(bars * pattern.timeSignature.beats * SAMPLE_RATE * 60 / pattern.bpm)
    val chunk = ShortArray(SAMPLE_RATE / 50)
    var position = 0
    while (position < samples.size) {
        stream.renderPcm(chunk, chunk.size)
        val count = minOf(chunk.size, samples.size - position)
        chunk.copyInto(samples, destinationOffset = position, endIndex = count)
        position += count
    }
    return samples
}

private fun writeWav(file: File, samples: ShortArray) {
    val bytes = ByteArray(samples.size * 2)
    samples.forEachIndexed { index, sample ->
        bytes[index * 2] = sample.toByte()
        bytes[index * 2 + 1] = (sample.toInt() shr 8).toByte()
    }
    val format = AudioFormat(SAMPLE_RATE.toFloat(), 16, 1, true, false)
    AudioSystem.write(AudioInputStream(ByteArrayInputStream(bytes), format, samples.size.toLong()), AudioFileFormat.Type.WAVE, file)
}

/** The reader the song's tabs, its lead line, are written for: a guitar in its standard tuning. */
private val guitarist = TabTuning("guitar", listOf(40, 45, 50, 55, 59, 64)).let { standard ->
    TabPlayer(
        selectors = listOf("guitar"),
        tuning = standard,
        hidesTabs = false,
        assumedTuning = { _, _ -> standard },
        stringName = Int::toString,
        notation = ChordNotation.STANDARD,
    )
}

private const val SAMPLE_RATE = 48_000

/** The name the tabs' notes, the tune, are written under. */
private const val LEAD = "lead"
private val DOUBLED = setOf("guitar", "mandolin", "banjo")

/** How loud an instrument comes in, of the level it has a bar later. */
private const val ENTRANCE_LEVEL = 0.6f
private const val SECOND_TAKE_SEED = 1964
private const val SECOND_TAKE_TICKS = 16
