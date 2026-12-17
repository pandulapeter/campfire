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
import com.pandulapeter.campfire.chordpro.tabs.PlayableTab
import com.pandulapeter.campfire.chordpro.tabs.TabPlayedBar
import com.pandulapeter.campfire.metronome.api.model.AccompanimentTrack
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice

/**
 * The notes of the tabs a loop plays as one engine track, the track [track] of the accompaniment: [sections] being the
 * loop's plays' bars in playing order (as `arrangeBacking` takes them, its first [MAX_LOOP_BARS] heard), [tabs] the tab
 * each of them plays (null for a grid's), [swings] the swing of the style heard under it (null where none is, a tab with
 * no style playing straight), and [timingOfSection] each one's meter and tempo.
 *
 * Each bar is heard as [tabSoundsOf] reads it, on its own system's instrument ([tabVoiceOf]; a mandolin's notes each
 * on its unison pair), every note [pitchShift] semitones above its pitch as written (`BackingPitch`: the shapes'
 * transposition and the capo, as they move a grid's chords) and its bar's own key change (`TabPlayedBar.keyChange`), in
 * the octave the tab writes wherever the page puts its frets, humanized as every track's hit is ([BackingTiming]). An
 * unreadable bar, a bar of no known tuning, and a bar of an instrument with no voice sound nothing and keep their
 * length.
 */
internal fun arrangeTabs(
    sections: List<List<GridPlayedBar>>,
    tabs: List<PlayableTab?>,
    swings: List<BackingSwing?>,
    timingOfSection: List<BackingSectionTiming>,
    pitchShift: Int,
    track: Int,
): AccompanimentTrack {
    val loopBars = minOf(sections.sumOf { it.size }, MAX_LOOP_BARS)
    val sectionOfBar = sectionOfBarOf(sections, loopBars)
    val barsIntoSection = barsIntoSectionOf(sections, loopBars)
    val timing = BackingTiming(sectionOfBar.map(timingOfSection::get))
    val hits = (0 until loopBars).flatMap { loopBar ->
        val section = sectionOfBar[loopBar]
        // A section sung over a tab goes through it as many times as its chords take, round its bars.
        val bar = tabs[section]?.bars?.takeIf { it.isNotEmpty() }?.let { it[barsIntoSection[loopBar] % it.size] } ?: return@flatMap emptyList()
        val voice = tabVoiceOf(bar.tuning?.instrument) ?: return@flatMap emptyList()
        tabSoundsOf(bar, swings[section]).map { sound ->
            val notes = listOf(sound.pitch + pitchShift + bar.keyChange)
            timing.hitOf(
                track = track,
                loopBar = loopBar,
                sound = BackingSound(start = sound.start, end = sound.end, strike = BackingSound.Strike.Chord, chord = null, emphasis = sound.emphasis),
                notes = notes,
                partners = if (voice == InstrumentVoice.MANDOLIN) notes else emptyList(),
                voice = voice,
            )
        }
    }
    return AccompanimentTrack(hits = hits.sortedBy { it.tick })
}

/**
 * One note of a tab's bar as it is heard, from [start] to [end] (fractions of the bar), sounding [pitch] as the tab
 * writes it, struck as [emphasis] says: legato softer.
 */
internal data class TabSound(val start: Double, val end: Double, val pitch: Int, val emphasis: BackingSound.Emphasis)

/**
 * The notes of [bar] in order: each at its moment's place in the bar, swung by [swing] where a style under the tab swings,
 * ringing to the next moment that strikes its string, else to the bar's end (the voice's release then dampens it), so a
 * picking pattern's open bass string rings under the notes picked after it. A bar its columns do not settle has no
 * moments, so it plays nothing.
 */
internal fun tabSoundsOf(bar: TabPlayedBar, swing: BackingSwing?): List<TabSound> {
    if (!bar.isReadable || bar.tuning == null || bar.steps <= 0) return emptyList()
    fun positionOf(step: Int) = (step.toDouble() / bar.steps).let { swing?.swungPosition(it) ?: it }
    return bar.moments.flatMapIndexed { index, moment ->
        moment.notes.map { note ->
            val next = bar.moments.drop(index + 1).firstOrNull { later -> later.notes.any { it.string == note.string } }
            TabSound(
                start = positionOf(moment.step),
                end = next?.let { positionOf(it.step) } ?: 1.0,
                pitch = note.pitch,
                emphasis = if (note.isLegato) BackingSound.Emphasis.LEGATO else BackingSound.Emphasis.NORMAL,
            )
        }
    }
}

/**
 * The voice a tab written for [instrument] (`TabTuning.instrument`, an instrument's id) is heard on: a guitar of any
 * number of strings the guitar's, a bass of four or five strings the bass's, and the ukulele's, the mandolin's, and the
 * banjo's their own; null for any other, whose tab is silent.
 */
internal fun tabVoiceOf(instrument: String?): InstrumentVoice? = when {
    instrument == null -> null
    instrument == GUITAR || instrument.startsWith("${GUITAR}_") -> InstrumentVoice.GUITAR
    instrument == BASS || instrument.startsWith("${BASS}_") -> InstrumentVoice.BASS
    instrument == "ukulele" -> InstrumentVoice.UKULELE
    instrument == "mandolin" -> InstrumentVoice.MANDOLIN
    instrument == "banjo" -> InstrumentVoice.BANJO
    else -> null
}

private const val GUITAR = "guitar"
private const val BASS = "bass"
