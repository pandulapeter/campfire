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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.grid.ChordProGrids
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.model.ChordVoicing
import com.pandulapeter.campfire.data.model.preferences.BackingMixer
import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.chords.model.songChordsOf
import com.pandulapeter.campfire.presentation.ui.chords.selectShape
import kotlin.coroutines.cancellation.CancellationException

/**
 * What a backing plays: a ChordPro [text] holding a grid, and the style it names or defines, read as `ui/backing`'s
 * readers read a song. The Backing screen's draft is one; a song's grid is the same text with the [pitch] its playback
 * gives it ([backingPitchOf]), so both are played by one path.
 */
data class BackingSource(
    val text: String,
    val pitch: BackingPitch = BackingPitch(shapeTransposition = 0, capo = 0),
)

/** Where the style a backing plays comes from, which the breadcrumbs name instead of the style. */
enum class BackingStyleKind {
    /** One Campfire ships, named by its id. */
    BUILT_IN,

    /** One the text defines itself. */
    CUSTOM,

    /** The automatic one of the grid's meter, where the text names none that is there and fits ([playedStyleOf]). */
    AUTOMATIC,
}

/**
 * A backing as the engine loops it: the [accompaniment] at full level, and the tempo and time signature the click counts
 * it in, the grid's.
 *
 * @param instruments The instrument of each of the accompaniment's tracks, in its order, null for one Campfire does not
 *   play: what [mixedBy] sets their levels by, so a fader changes nothing that was arranged.
 * @param barsIntoSection The bar of the pattern each loop bar plays (how far into its section it is, round the pattern's
 *   own length), [Accompaniment.bars] long: the bar the step grid lights.
 */
data class BackingLoop(
    val accompaniment: Accompaniment,
    val bpm: Int,
    val timeSignature: TimeSignature,
    val styleKind: BackingStyleKind,
    val instruments: List<BackingInstrument?>,
    val barsIntoSection: List<Int>,
) {

    /**
     * The accompaniment with each track at its kind's level in [mixer], times its own in [trackMix] (the groovebox's);
     * a track Campfire does not play stays silent. The automatic style is none of the tracks [trackMix] was set for, so
     * it is heard whole.
     */
    fun mixedBy(mixer: BackingMixer, trackMix: BackingTrackMix = BackingTrackMix()) = accompaniment.copy(
        tracks = accompaniment.tracks.mapIndexed { index, track ->
            val ownLevel = if (styleKind == BackingStyleKind.AUTOMATIC) 1f else trackMix.levelOf(index)
            track.copy(level = instruments.getOrNull(index)?.let { mixer.levelOf(BackingMixKind.of(it)) * ownLevel } ?: 0f)
        },
    )
}

/**
 * The loop [source] plays, or null where no chord sounds in any of its grids. Every grid with a bar is played, one where no
 * chord sounds with its drums alone, one after another in the order the text writes them (the sections of a chart), then
 * round from the first, at the `{tempo}` and
 * `{time}` in force at the first one's first line (120 and 4/4 where it names none): a loop has one of each. The style is the one
 * `{x_campfire_backing}` names, the text's own before a built-in of that id, or the automatic one ([playedStyleOf]).
 * A guitar track plays the shapes `ui/chords` picks for the standard guitar: the text's `{define}`, then the player's
 * pick in [storedShapes] (`UserPreferences.storedChordShapes` of [ChordTuning.GUITAR]), then the app's first. The search
 * for a shape is slow, so this is called off the main thread.
 */
suspend fun backingLoopOf(source: BackingSource, storedShapes: Map<String, String>, referencePitch: Int): BackingLoop? {
    val song = ChordProTransposer.transpose(ChordProParser.parse(source.text), source.pitch.shapeTransposition)
    val grids = ChordProGrids.gridsOf(song)
    if (grids.none { grid -> grid.bars.any { bar -> bar.chords.any { it.name != null } } }) return null
    val grid = grids.first()
    val timeSignature = grid.time?.let(TimeSignature::parse) ?: TimeSignature.COMMON_TIME
    val bpm = MetronomePattern.coerceBpm(ChordProTempo.parse(grid.tempo) ?: MetronomePattern.DEFAULT_BPM)
    val name = ChordProBacking.styleNameOf(song.metadata)
    val custom = name?.let { ChordProBacking.styleIn(source.text, it) }
    val named = custom ?: name?.let { readBuiltInStyle(it) }
    val style = playedStyleOf(named, timeSignature)
    val styleKind = when {
        named == null || !named.fits(timeSignature) -> BackingStyleKind.AUTOMATIC
        custom != null -> BackingStyleKind.CUSTOM
        else -> BackingStyleKind.BUILT_IN
    }
    val sections = grids.map { it.bars }
    val accompaniment = arrangeBacking(
        sections = sections,
        style = style,
        setting = BackingSetting(timeSignature = timeSignature, bpm = bpm, capo = source.pitch.capo, referencePitch = referencePitch),
        guitarVoicingOf = guitarVoicingsOf(song, storedShapes),
    ) ?: return null
    return BackingLoop(
        accompaniment = accompaniment,
        bpm = bpm,
        timeSignature = timeSignature,
        styleKind = styleKind,
        instruments = style.tracks.map { it.kind },
        barsIntoSection = barsIntoSectionOf(sections, accompaniment.bars),
    )
}

/** The built-in style [id] names, or null where it names none or its file cannot be read: the automatic one plays then. */
private suspend fun readBuiltInStyle(id: String): BackingStyle? = try {
    BuiltInBackingStyles.read(id)
} catch (exception: CancellationException) {
    throw exception
} catch (_: Exception) {
    println("Backing style file unreadable, playing the automatic style")
    null
}

/**
 * The shape a guitar track plays each chord of [song] with, by the name the grid writes, as `selectShape` picks it for
 * the standard guitar. A name another spelling of the same chord stands for (`(G)` beside `G`) is found by its notes.
 */
private fun guitarVoicingsOf(song: ChordProSong, storedShapes: Map<String, String>): (String) -> ChordVoicing? {
    val chords = songChordsOf(song = song, notation = ChordNotation.STANDARD, tuning = ChordTuning.GUITAR)
        .map { chord -> chord to selectShape(chord = chord, tuning = ChordTuning.GUITAR, storedShapes = storedShapes).shape }
    val byName = chords.associate { (chord, shape) -> (chord.spelling ?: chord.name) to shape }
    val byChord = chords.associate { (chord, shape) -> chord.chord to shape }
    return { name -> byName[name] ?: ChordProChords.parse(name)?.let(byChord::get) }
}
