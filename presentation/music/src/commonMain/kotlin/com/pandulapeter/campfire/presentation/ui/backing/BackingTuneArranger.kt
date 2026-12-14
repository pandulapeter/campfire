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

import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.metronome.api.model.AccompanimentTrack
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice

/**
 * The melodies of the tunes a loop plays as one engine track, the track [track] of the accompaniment, as [arrangeTabs]
 * places the tabs' notes: [sections] the loop's plays' bars, [tunes] the tune each plays (null for any other play), and
 * [timingOfSection] each one's meter and tempo.
 *
 * Every note is a held [InstrumentVoice.TONE], a plain tone standing apart from every style's instruments (a melody on
 * the keys under a style's keys would be lost in them), [pitchShift] semitones above its pitch as written, as a tab's
 * notes are moved, ringing for its whole length, a tie and all. Two voices of a tune on one pitch at once sound one note,
 * since a held tone struck twice beats against itself.
 */
internal fun arrangeTunes(
    sections: List<List<GridPlayedBar>>,
    tunes: List<PlayableTune?>,
    timingOfSection: List<BackingSectionTiming>,
    pitchShift: Int,
    track: Int,
): AccompanimentTrack {
    val loopBars = minOf(sections.sumOf { it.size }, MAX_LOOP_BARS)
    val sectionOfBar = sectionOfBarOf(sections, loopBars)
    val barsIntoSection = barsIntoSectionOf(sections, loopBars)
    val timing = BackingTiming(sectionOfBar.map(timingOfSection::get))
    val notesOfBar = tunes.map { tune -> tune?.notes?.distinctBy { Triple(it.bar, it.beat, it.midiNote) }?.groupBy { it.bar }.orEmpty() }
    val hits = (0 until loopBars).flatMap { loopBar ->
        val section = sectionOfBar[loopBar]
        val tune = tunes[section]?.takeIf { it.bars.isNotEmpty() } ?: return@flatMap emptyList()
        val beats = timingOfSection[section].timeSignature.beats.toDouble()
        notesOfBar[section][barsIntoSection[loopBar] % tune.bars.size].orEmpty().map { note ->
            timing.hitOf(
                track = track,
                loopBar = loopBar,
                sound = BackingSound(
                    start = note.beat / beats,
                    end = (note.beat + note.beats) / beats,
                    strike = BackingSound.Strike.Chord,
                    chord = null,
                    emphasis = BackingSound.Emphasis.NORMAL,
                ),
                notes = listOf(note.midiNote + pitchShift),
                partners = emptyList(),
                voice = InstrumentVoice.TONE,
            )
        }
    }
    return AccompanimentTrack(hits = hits.sortedBy { it.tick })
}

/** The melody's level under the band's: a guide to sing or play along to, not a lead over it. */
internal const val MELODY_LEVEL = 0.7f
