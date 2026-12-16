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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.ChordProPlays
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.model.TabTuning
import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.AccompanimentHit
import com.pandulapeter.campfire.metronome.api.model.AccompanimentTrack
import com.pandulapeter.campfire.metronome.api.model.InstrumentHit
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
 * Writes the music of a promotional video into [output]: the [song], a ChordPro file with its own backing styles, as the
 * app itself arranges and synthesizes it, a WAV file for each instrument so that the video's mix can place them. Beside
 * them, for a mix to use or leave: a second take of each strummed or picked instrument (`guitar-2.wav`, [secondTake]), as a
 * record doubles them; the tune once more on a mandolin (`lead-2.wav`); the same engine's clicks (`click.wav`); and under
 * a section labelled [TUNER_SECTION] its plucked string brought into tune (`tuner.wav`). Every file starts on the video's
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
        write(name, stem)
        if (name in DOUBLED) write("$name-2", stem.secondTake(voice = null))
        if (name == LEAD) write("$name-2", stem.secondTake(voice = InstrumentVoice.MANDOLIN))
    }
    writeWav(File(output, "click.wav"), samplesOf(click, bars = accompaniment.bars))
    val plays = ChordProPlays.playsOf(ChordProParser.parse(text), guitarist)
    val tuner = plays.indexOfFirst { it.grid?.label == TUNER_SECTION }
    if (tuner >= 0) writeWav(File(output, "tuner.wav"), tunedString(click, firstBar = plays.take(tuner).sumOf { it.bars.size }, bars = accompaniment.bars))
}

/**
 * The part played again by somebody else, or on [voice]: every hit a few milliseconds later than the first take's and a
 * little softer, differently each time, on an instrument tuned a hair sharper, so that the two heard left and right are
 * wide rather than one sound twice.
 */
private fun Accompaniment.secondTake(voice: InstrumentVoice?): Accompaniment {
    val random = Random(SECOND_TAKE_SEED)
    return copy(
        referencePitch = referencePitch + 1,
        tracks = tracks.map { track ->
            track.copy(
                hits = track.hits.map { (tick, hit) ->
                    AccompanimentHit(
                        tick = tick + random.nextInt(SECOND_TAKE_TICKS),
                        hit = hit.copy(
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

/** The tuner scene's string from [firstBar] on: a pluck on each half bar of two, each nearer to its pitch ([TUNED_STRING]). */
private fun tunedString(click: MetronomePattern, firstBar: Int, bars: Int): ShortArray {
    val string = samplesOf(click.copy(volume = 0f), bars)
    val framesPerBar = string.size / bars
    TUNED_STRING.forEachIndexed { index, referencePitch ->
        val pluck = AccompanimentHit(tick = 0, hit = InstrumentHit(notes = listOf(G_STRING), durationMillis = PLUCK_MILLIS))
        val tuned = Accompaniment(tracks = listOf(AccompanimentTrack(listOf(pluck))), bars = 2, referencePitch = referencePitch, isPlayedOnce = true)
        val start = firstBar * framesPerBar + index * framesPerBar / 2
        samplesOf(click.copy(accompaniment = tuned, isClickSounding = false), bars = 2).forEachIndexed { frame, sample ->
            if (start + frame < string.size) string[start + frame] = (string[start + frame] + sample).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }
    return string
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
private const val SECOND_TAKE_SEED = 1964
private const val SECOND_TAKE_TICKS = 16

/** The pitch of A each pluck of the tuner scene's string is tuned against, up from flat as the scripted needle comes in (`Promo.kt`). */
private val TUNED_STRING = listOf(431, 434, 437, 440)
private const val TUNER_SECTION = "Tuner"
private const val G_STRING = 55
private const val PLUCK_MILLIS = 1_400
