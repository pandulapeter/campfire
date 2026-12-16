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
import com.pandulapeter.campfire.metronome.api.model.AccompanimentTrack
import com.pandulapeter.campfire.metronome.api.model.InstrumentHit
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.metronome.implementation.ClickStream
import com.pandulapeter.campfire.presentation.ui.backing.BackingSource
import com.pandulapeter.campfire.presentation.ui.backing.backingLoopOf
import java.io.ByteArrayInputStream
import java.io.File
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem

/**
 * Writes the music of the promotional video into [output]: the [song], a ChordPro file with its own backing styles, as
 * the app itself arranges and synthesizes it, a WAV file for each instrument so that the video's mix can place them, and
 * beside them what the video's metronome and tuner scenes sound, the same engine's clicks (`click.wav`) and plucked string
 * (`tuner.wav`). Every file starts on the video's first frame and is as long as the song.
 */
internal suspend fun renderPromoSoundtrack(song: File, output: File) {
    val loop = checkNotNull(backingLoopOf(source = BackingSource(text = song.readText(), tabs = guitarist), storedShapes = emptyMap(), referencePitch = 440)) {
        "The promo video's song plays no chord."
    }
    val accompaniment = loop.accompaniment
    println("The promo video's music is ${accompaniment.bars} bars long")
    output.deleteRecursively()
    output.mkdirs()
    val stems = accompaniment.tracks.indices.groupBy { loop.instruments[it]?.id ?: "lead" }
    stems.forEach { (name, tracks) ->
        val stem = accompaniment.copy(
            tracks = accompaniment.tracks.mapIndexed { index, track -> track.copy(level = if (index in tracks) 1f else 0f) },
            isPlayedOnce = true,
        )
        writeWav(File(output, "$name.wav"), samplesOf(pattern(stem), bars = accompaniment.bars))
    }
    val clicks = samplesOf(MetronomePattern(bpm = BPM, timeSignature = SIX_EIGHT), bars = accompaniment.bars)
    writeWav(File(output, "click.wav"), clicks)
    val string = ShortArray(clicks.size)
    TUNED_STRING.forEach { (eighth, referencePitch) ->
        val pluck = AccompanimentHit(tick = 0, hit = InstrumentHit(notes = listOf(G_STRING), durationMillis = PLUCK_MILLIS))
        val tuned = Accompaniment(tracks = listOf(AccompanimentTrack(listOf(pluck))), bars = 2, referencePitch = referencePitch, isPlayedOnce = true)
        val start = eighth * SAMPLE_RATE * 60 / BPM
        samplesOf(pattern(tuned), bars = 2).forEachIndexed { index, sample ->
            if (start + index < string.size) string[start + index] = (string[start + index] + sample).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }
    writeWav(File(output, "tuner.wav"), string)
}

private fun pattern(accompaniment: Accompaniment) =
    MetronomePattern(bpm = BPM, timeSignature = SIX_EIGHT, accompaniment = accompaniment, isClickSounding = false)

private fun samplesOf(pattern: MetronomePattern, bars: Int): ShortArray {
    val stream = ClickStream(SAMPLE_RATE, pattern)
    val samples = ShortArray(bars * SIX_EIGHT.beats * SAMPLE_RATE * 60 / BPM)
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

private val SIX_EIGHT = TimeSignature(beats = 6, unit = 8)
private const val SAMPLE_RATE = 48_000

/** Eighth notes a minute: 15 of the video's frames each, 90 a bar. */
private const val BPM = 240

/**
 * The tuner scene's string: the eighth of the video each pluck falls on, and the pitch of A it is tuned against, which
 * brings it up from flat into tune as the scripted needle comes in (`Promo.kt`).
 */
private val TUNED_STRING = listOf(24 * 6 to 431, 24 * 6 + 3 to 434, 25 * 6 to 437, 25 * 6 + 3 to 440)
private const val G_STRING = 55
private const val PLUCK_MILLIS = 1_400
