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
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.chordpro.grid.GridShortBars
import com.pandulapeter.campfire.chordpro.model.ChordVoicing
import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.AccompanimentSpan
import com.pandulapeter.campfire.metronome.api.model.AccompanimentTrack

/**
 * [sections] (each a `PlayableGrid`'s bars, in playing order, naming the shapes fingered, see [BackingPitch]) played one
 * after another in [style] as the engine's loop: [arrangeBacking] with one style for every section.
 */
fun arrangeBacking(
    sections: List<List<GridPlayedBar>>,
    style: BackingStyle,
    setting: BackingSetting,
    guitarVoicingOf: (chordName: String) -> ChordVoicing?,
): Accompaniment? = arrangeBacking(sections, listOf(style), List(sections.size) { 0 }, setting, guitarVoicingOf)

/**
 * [sections] (each a `PlayableGrid`'s bars, in playing order, naming the shapes fingered, see [BackingPitch]) played one
 * after another as the engine's loop, which is the chart's heard bars, each section in the style of [styles] that
 * [styleOfSection] names for it: one track for each track of each of [styles], in their order, the tracks of a style
 * sounding only in the bars of the sections playing it, a track on an instrument Campfire does not know muted (no hits,
 * at level 0), so a mixer's rows can follow the styles'. A pattern restarts where each section starts
 * ([barsIntoSectionOf]). A bar of a chart counted a cell to the beat that holds fewer beats than the meter's is that
 * short ([GridShortBars.of]). A section's last bar plays its style's fills in place of the tracks they fill ([fillBarsOf]),
 * a swung style's off-beats are moved later ([BackingSwing]), and a bar opening on a hold holds on the sound before it
 * ([tiedOverBarLines]). Each section plays in its own meter and tempo ([BackingSetting.sectionTimings]), which reach the
 * engine at its first bar where they change (`Accompaniment.spans`). The rules are `ui/backing/CLAUDE.md`'s.
 *
 * Only the first [MAX_LOOP_BARS] bars are heard. Null where a style is written for another meter than a section playing
 * it is in, or no section has a bar: the caller plays [playedStyleOf] instead, which is the style itself where it fits
 * and the automatic one of the meter otherwise.
 *
 * @param guitarVoicingOf The shape a guitar track plays a chord name with, as `ui/chords` picks it for the standard
 *   guitar (the song's `{define}`, then the player's pick, then the app's first), or null for a close voicing of its tones.
 * @param ensureActive Called before each track is arranged, throwing where the arrangement is no longer wanted (a newer
 *   edit's has started), so that a long chart stops being arranged for nothing.
 */
fun arrangeBacking(
    sections: List<List<GridPlayedBar>>,
    styles: List<BackingStyle>,
    styleOfSection: List<Int>,
    setting: BackingSetting,
    guitarVoicingOf: (chordName: String) -> ChordVoicing?,
    ensureActive: () -> Unit = {},
): Accompaniment? {
    val timingOfSection = sections.indices.map { setting.sectionTimings.getOrNull(it) ?: BackingSectionTiming(setting.timeSignature, setting.bpm) }
    val metersOfStyle = styles.indices.map { styleIndex ->
        sections.indices.filter { styleOfSection.getOrElse(it) { 0 } == styleIndex }.map { timingOfSection[it].timeSignature }.ifEmpty { listOf(setting.timeSignature) }
    }
    if (styles.indices.any { styleIndex -> metersOfStyle[styleIndex].any { !styles[styleIndex].fits(it) } }) return null
    // Every grid of a chart is heard one after another, so a text of several long grids could pass what one loop holds.
    val heard = sections.asSequence().flatten().take(MAX_LOOP_BARS).toList().takeIf { it.isNotEmpty() } ?: return null
    val loopBars = heard.size
    val barsIntoSection = barsIntoSectionOf(sections, loopBars)
    val sectionOfBar = sectionOfBarOf(sections, loopBars)
    val styleOfBar = sectionOfBar.map { styleOfSection.getOrElse(it) { 0 } }
    val timingOfBar = sectionOfBar.map { timingOfSection[it] }
    val beatsOfBar = timingOfBar.map { it.timeSignature.beats }
    val shortBars = GridShortBars.of(heard, beatsOfBar)
    val timing = BackingTiming(timingOfBar)
    val fillBars = fillBarsOf(sectionOfBar)
    val swings = styles.map(::BackingSwing)
    val chords = mutableMapOf<String, SoundingChord?>()
    val chordOf = { name: String -> chords.getOrPut(name) { soundingChordOf(name, setting.capo, guitarVoicingOf) } }
    val tracks = styles.flatMapIndexed { styleIndex, style -> style.tracks.map { styleIndex to it } }.mapIndexed { index, (styleIndex, track) ->
        ensureActive()
        val instrument = track.kind ?: return@mapIndexed AccompanimentTrack(hits = emptyList(), level = 0f)
        val notes = BackingInstrumentNotes(instrument, chordOf)
        fun isHeard(loopBar: Int) = styleOfBar[loopBar] == styleIndex && isHeardIn(track, styles[styleIndex].tracks, fillBars[loopBar])

        // A fill is one bar, its first, whatever bar of the pattern the section is in.
        fun patternBarOf(loopBar: Int) = if (track.isFill) 0 else barsIntoSection[loopBar]
        fun lengthOf(loopBar: Int) = (shortBars[loopBar] ?: beatsOfBar[loopBar]).toDouble() / beatsOfBar[loopBar]
        fun read(loopBar: Int, tie: BackingSound?): List<BackingSound> {
            if (!isHeard(loopBar)) return emptyList()
            val previousChord = if (instrument == BackingInstrument.BASS) chordBefore(heard, loopBar) else null
            // A short bar is the first beats of a whole one: the pattern laid over it as over any bar, cut at its end.
            val beats = beatsOfBar[loopBar]
            val bar = wholeBarOf(heard[loopBar], shortBars[loopBar] ?: beats, beats)
            return swings[styleIndex].swung(soundsOf(track.pattern, bar, patternBarOf(loopBar), beats, instrument == BackingInstrument.BASS, previousChord, tie))
                .cutTo(lengthOf(loopBar))
        }
        val pattern = track.pattern
        // A drum's hit lasts its own sound, so nothing is tied on it, and a chord struck again would add a hit.
        val written = if (pattern is BackingPattern.Steps && pattern.bars.isNotEmpty() && !instrument.isDrum) {
            val opensOnHold = { loopBar: Int -> isHeard(loopBar) && pattern.bars[patternBarOf(loopBar) % pattern.bars.size].firstOrNull()?.played is BackingStep.Hold }
            tiedOverBarLines(loopBars, ::read, opensOnHold, ::lengthOf, timingOfBar, notes.voice.isHeld, timing::barMillisOf)
        } else {
            (0 until loopBars).map { read(it, tie = null) }
        }
        val sounds = if (notes.voice.isHeld) heldOverBarLines(written, timingOfBar, timing::barMillisOf) else written
        val hits = sounds.flatMapIndexed { loopBar, barSounds ->
            barSounds.flatMap { sound ->
                notes.notesOf(sound)?.let {
                    timing.hitsOf(track = index, loopBar = loopBar, sound = sound, notes = it, partners = notes.partnersOf(it), voice = notes.voice)
                }.orEmpty()
            }
        }
        AccompanimentTrack(hits = hits.sortedBy { it.tick })
    }
    return Accompaniment(
        tracks = tracks,
        bars = loopBars,
        referencePitch = setting.referencePitch,
        countInBars = setting.countInBars,
        shortBars = shortBars,
        pickupBars = shortBars.keys.filterTo(mutableSetOf()) { heard[it].isPickup },
        spans = spansOf(timingOfBar),
    )
}

/** The tempo and meter map of a loop whose bars play at [timingOfBar]: a span from bar zero, and one where either changes. */
private fun spansOf(timingOfBar: List<BackingSectionTiming>) = timingOfBar.indices
    .filter { it == 0 || timingOfBar[it] != timingOfBar[it - 1] }
    .map { AccompanimentSpan(firstBar = it, timeSignature = timingOfBar[it].timeSignature, bpm = timingOfBar[it].bpm) }

private fun soundsOf(
    pattern: BackingPattern,
    bar: GridPlayedBar,
    patternBar: Int,
    beats: Int,
    isRootOnChange: Boolean,
    previousChord: String?,
    tie: BackingSound?,
): List<BackingSound> = when (pattern) {
    is BackingPattern.Steps -> pattern.bars.takeIf { it.isNotEmpty() }?.let { stepSoundsOf(it[patternBar % it.size].map { step -> step.played }, bar, isRootOnChange, previousChord, tie) }.orEmpty()
    BackingPattern.Strum -> strumSoundsOf(bar, beats)
}

/**
 * The chord sounding at the end of the bar before [loopBar] in the loop, the loop's last bar before its first so that
 * every pass plays the same; a bar naming no chord continues the one before it.
 */
private fun chordBefore(bars: List<GridPlayedBar>, loopBar: Int) =
    (1..bars.size).firstNotNullOfOrNull { back -> bars[(loopBar - back).mod(bars.size)].chords.lastOrNull()?.name }

/**
 * For each of the loop's [loopBars] bars, how far into its section's heard bars it is: the bar a pattern plays there,
 * round the pattern's own length. A section's repeat passes are its heard bars, so a pattern runs on through them.
 */
internal fun barsIntoSectionOf(sections: List<List<GridPlayedBar>>, loopBars: Int): List<Int> =
    sections.asSequence().flatMap { it.indices }.take(loopBars).toList()

/** For each of the loop's [loopBars] bars, the index of the section of [sections] it is a heard bar of. */
internal fun sectionOfBarOf(sections: List<List<GridPlayedBar>>, loopBars: Int): List<Int> =
    sections.indices.asSequence().flatMap { section -> List(sections[section].size) { section } }.take(loopBars).toList()

/** The most bars one loop holds: the first of a longer chart are heard. */
internal const val MAX_LOOP_BARS = 4_096
