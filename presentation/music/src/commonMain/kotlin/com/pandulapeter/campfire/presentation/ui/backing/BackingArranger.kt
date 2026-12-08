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

import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.chordpro.model.ChordVoicing
import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.AccompanimentTrack

/**
 * [bars] (a `PlayableGrid`'s, in playing order, naming the shapes fingered, see [BackingPitch]) played in [style] as the
 * engine's loop: one track for each of the style's tracks, in its order, a track on an instrument Campfire does not know
 * muted (no hits, at level 0), so a mixer's rows can follow the style's. The rules are `ui/backing/CLAUDE.md`'s.
 *
 * Only the first [MAX_LOOP_BARS] bars are heard. Null where the style is written for another meter than
 * [BackingSetting.timeSignature], or there is no bar: the caller plays [playedStyleOf] instead, which is the style itself
 * where it fits and the automatic one of the meter otherwise.
 *
 * @param guitarVoicingOf The shape a guitar track plays a chord name with, as `ui/chords` picks it for the standard
 *   guitar (the song's `{define}`, then the player's pick, then the app's first), or null for a close voicing of its tones.
 */
fun arrangeBacking(
    bars: List<GridPlayedBar>,
    style: BackingStyle,
    setting: BackingSetting,
    guitarVoicingOf: (chordName: String) -> ChordVoicing?,
): Accompaniment? {
    if (bars.isEmpty() || !style.fits(setting.timeSignature)) return null
    // Every grid of a chart is heard one after another, so a text of several long grids could pass what one loop holds.
    val heard = bars.take(MAX_LOOP_BARS.toInt())
    val loopBars = loopBarsOf(heard.size, style.tracks)
    val timing = BackingTiming(beats = setting.timeSignature.beats, bpm = setting.bpm.coerceAtLeast(1), loopBars = loopBars)
    val chords = mutableMapOf<String, SoundingChord?>()
    val chordOf = { name: String -> chords.getOrPut(name) { soundingChordOf(name, setting.capo, guitarVoicingOf) } }
    val tracks = style.tracks.mapIndexed { index, track ->
        val instrument = track.kind ?: return@mapIndexed AccompanimentTrack(hits = emptyList(), level = 0f)
        val notes = BackingInstrumentNotes(instrument, chordOf)
        val written = (0 until loopBars).map { loopBar ->
            val previousChord = if (instrument == BackingInstrument.BASS) chordBefore(heard, loopBar) else null
            soundsOf(track.pattern, heard, loopBar, setting.timeSignature.beats, instrument == BackingInstrument.BASS, previousChord)
        }
        val sounds = if (notes.voice.isHeld) heldOverBarLines(written, barMillis = timing.barMillis) else written
        val hits = sounds.flatMapIndexed { loopBar, barSounds ->
            barSounds.mapNotNull { sound ->
                notes.notesOf(sound)?.let { timing.hitOf(track = index, loopBar = loopBar, sound = sound, notes = it, voice = notes.voice) }
            }
        }
        AccompanimentTrack(hits = hits.sortedBy { it.tick })
    }
    return Accompaniment(tracks = tracks, bars = loopBars, referencePitch = setting.referencePitch, countInBars = setting.countInBars)
}

private fun soundsOf(
    pattern: BackingPattern,
    bars: List<GridPlayedBar>,
    loopBar: Int,
    beats: Int,
    isRootOnChange: Boolean,
    previousChord: String?,
): List<BackingSound> {
    val bar = bars[loopBar % bars.size]
    return when (pattern) {
        is BackingPattern.Steps -> pattern.bars.takeIf { it.isNotEmpty() }?.let { stepSoundsOf(it[loopBar % it.size], bar, isRootOnChange, previousChord) }.orEmpty()
        BackingPattern.Strum -> strumSoundsOf(bar, beats)
    }
}

/**
 * The chord sounding at the end of the bar before [loopBar] in the loop, the loop's last bar before its first so that
 * every pass plays the same; a bar naming no chord continues the one before it.
 */
private fun chordBefore(bars: List<GridPlayedBar>, loopBar: Int) =
    (1..bars.size).firstNotNullOfOrNull { back -> bars[(loopBar - back).mod(bars.size)].chords.lastOrNull()?.name }

/**
 * The loop's length: until the grid and every pattern come round together, so a two-bar pattern over a three-bar grid
 * plays all six before it repeats; where that would pass [MAX_LOOP_BARS], the grid's own length, each pattern starting
 * over with it.
 */
private fun loopBarsOf(gridBars: Int, tracks: List<BackingTrack>): Int {
    val patternBars = tracks.mapNotNull { (it.pattern as? BackingPattern.Steps)?.bars?.size?.takeIf { size -> size > 0 } }
    val loop = patternBars.fold(gridBars.toLong()) { loop, bars -> if (loop > MAX_LOOP_BARS) loop else loop / gcd(loop, bars.toLong()) * bars }
    return if (loop > MAX_LOOP_BARS) gridBars else loop.toInt()
}

private tailrec fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)

/** The most bars one loop holds: the first of a longer chart are heard, and no pattern lengthens a loop past it. */
private const val MAX_LOOP_BARS = 4_096L
