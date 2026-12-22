/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.playing

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields
import com.pandulapeter.campfire.chordpro.scales.SongKeys
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.presentation.mapper.toPreferFlats

/**
 * How a song file is rewritten to say how it is played where it is shared from, for another ChordPro app to play it the
 * same way: its chords as the shapes fingered above the capo played, which is what a file's chords are, so that the
 * written capo raises them to what sounds here, whichever way the reader reads a capo.
 *
 * @param semitones How far the file's chords, its `{key}`, its `{define}`s, and its tabs' frets move.
 * @param capo The `{capo}` to write, none for 0; null where the file's own is the one played.
 * @param tempo The `{tempo}` to write; null where the file's own is the one played.
 * @param transposition The reader's own transposition, which names the change alongside [capo] and [tempo] as the song's
 *   steppers do; it is not [semitones], which a capo moved too. 0 where the chords stay as the file has them.
 * @param preferFlats The reader's accidentals, as the PDF spells the chords with them; null to follow the song.
 */
data class SongAsPlayed(
    val semitones: Int,
    val capo: Int?,
    val tempo: Int?,
    val transposition: Int,
    val preferFlats: Boolean?,
) {

    /**
     * [text] rewritten, every other byte of it kept: its comments, its layout. Chords that do not move keep
     * their spelling too, which the reader's accidentals would otherwise respell. The song's later changes of tempo are
     * scaled with [tempo] as the page plays them ([withTempo]). A `{key}` naming what sounds above the file's own capo is
     * true with that capo alone, so another capo is written under the key of the chords, which every reader finds.
     *
     * @param selectors The instrument of the reader whose values these are (`ChordProConditionals.resolved`): the lines
     *   rewritten are the ones this reader reads (`ChordProMetadataFields.set`), a `{capo-guitar: 5}` kept a guitar's
     *   line. Null for a song read as written, which is how an export goes out.
     * @param keyOfChords The key the chords of [text] are in where it is a capo chart ([keyOfChordsIn]), for a caller who
     *   knows it already; asked for only where a capo is written.
     */
    fun applyTo(
        text: String,
        selectors: List<String>? = null,
        keyOfChords: () -> String? = { keyOfChordsIn(text.readBy(selectors)) },
    ): String = ChordProMetadataFields.set(
        text = (if (capo == null) text else text.withKey(keyOfChords(), selectors)).transposed().withTempoChangesScaled(selectors),
        values = buildMap {
            capo?.let { put(ChordProMetadataFields.Field.CAPO, it.takeIf { fret -> fret != 0 }?.toString()) }
            tempo?.let { put(ChordProMetadataFields.Field.TEMPO, it.toString()) }
        },
        selectors = selectors,
    )

    private fun String.withKey(key: String?, selectors: List<String>?) =
        if (key == null) this else ChordProMetadataFields.set(text = inStandardNotation(), values = mapOf(ChordProMetadataFields.Field.KEY to key), selectors = selectors)

    private fun String.transposed() = if (semitones == 0) this else ChordProTransposer.transposeText(inStandardNotation(), semitones, preferFlats)

    /** A file in another notation, put into the library by hand or by sync, is moved by the chords its page reads in it. */
    private fun String.inStandardNotation() = ChordProNotation.convertText(this, ChordNotation.STANDARD, ChordNotation.STANDARD)

    /**
     * Each change of tempo in the body at its ratio to the song's own tempo, read as [withTempo] reads it. This runs
     * before the opening tempo is set: where the header names none, the song's own is its first readable change, which
     * scales to exactly [tempo] here and is then found already saying it, rather than being scaled a second time. A value
     * with no number is kept, as the page plays it as written, and so is one the metronome's range holds at its own
     * number, which keeps its spelling (`{tempo: 30 bpm}`).
     */
    private fun String.withTempoChangesScaled(selectors: List<String>?): String {
        val playedBpm = tempo ?: return this
        val songFileBpm = ChordProTempo.parse(ChordProParser.parseMetadata(readBy(selectors)).tempo)?.let(MetronomePattern::coerceBpm)
        if (songFileBpm == null || songFileBpm == playedBpm) return this
        return ChordProMetadataFields.mapTempoChanges(this) { value ->
            ChordProTempo.parse(value)?.let { sectionFileBpm ->
                sectionBpm(MetronomePattern.coerceBpm(sectionFileBpm), songFileBpm, playedBpm).takeIf { it != sectionFileBpm }?.toString()
            }
        }
    }
}

/**
 * How [playback] would be written into its song's file, or null where the file already says it all. The capo written is
 * the one shown ([isCapoShownFor]): what sounds here is the file's chords moved by [soundingTransposition], so the shapes
 * above a capo of `c` are those chords moved down by `c`. Where no capo is shown, for a keyboard player who keeps the
 * key, the file's own capo is taken as the one played, so its chords move by the reader's transposition alone and its
 * `{capo}` stays, for the guitarist the file goes to: a capo override nobody is shown is not written. What a switch
 * hides is not written either, as it is neither named nor reset: the chords and the capo stay as the file has them with
 * the chords switched off, and the tempo with the metronome switched off.
 *
 * @param isKeyShown Whether the key is shown without the chords, as in a setlist: the chords then move to the key that is
 *   named above the file's own capo, which stays.
 */
fun songAsPlayedOf(playback: SongPlayback, preferences: UserPreferences?, isKeyShown: Boolean = false): SongAsPlayed? {
    val areChordsShown = preferences?.areChordsEnabled != false
    val capo = if (areChordsShown && playback.isCapoShownFor(preferences)) playback.capo.fret else playback.capo.songFret
    val areChordsMoved = areChordsShown || isKeyShown
    return songAsPlayedOf(playback, preferences, capo = capo, semitones = if (areChordsMoved) wrapTransposition(playback.soundingTransposition - capo) else 0, areChordsMoved = areChordsMoved)
}

private fun songAsPlayedOf(playback: SongPlayback, preferences: UserPreferences?, capo: Int, semitones: Int, areChordsMoved: Boolean): SongAsPlayed? {
    val areChordsShown = preferences?.areChordsEnabled != false
    val writtenCapo = capo.takeIf { areChordsShown && it != playback.capo.songFret }
    val tempo = playback.tempo.takeUnless { it.isDefault || preferences?.isMetronomeEnabled == false }?.bpm
    return if (semitones == 0 && writtenCapo == null && tempo == null) {
        null
    } else {
        SongAsPlayed(
            semitones = semitones,
            capo = writtenCapo,
            tempo = tempo,
            transposition = if (areChordsMoved) playback.transposition else 0,
            preferFlats = preferences?.chordSpelling?.accidentals?.toPreferFlats(),
        )
    }
}

/** [text] of the song file [fileName] as it goes out: rewritten where this names how it is played, else as stored. */
fun Map<String, SongAsPlayed>.rewritten(fileName: String, text: String) = this[fileName]?.applyTo(text) ?: text

/** What one Move to song file writes into the song's file ([PlayingOverrides.saveIntoSong]). */
enum class SongSavePart {

    /** The Tempo sheet's: [tempoAlone]. */
    TEMPO,

    /** The Playing sheet's: [withoutTempo]. */
    PLAYING,

    /** The link screen's, for a song shared as its file has it: all of it in one step, which one Undo takes back. */
    EVERYTHING,
}

/**
 * What [part] writes of [playback] into its song's file, or null where the file already says it all. With the chords
 * switched off, a key shown all the same ([isKeyShown], see [songAsPlayedOf]) moves the chords by the transposition alone:
 * a capo override nobody is shown stays, and goes on raising the song as it did.
 */
fun songSaveOf(playback: SongPlayback, preferences: UserPreferences?, part: SongSavePart, isKeyShown: Boolean): SongAsPlayed? {
    val written = if (preferences?.areChordsEnabled == false && isKeyShown) {
        songAsPlayedOf(playback, preferences, capo = playback.capo.songFret, semitones = wrapTransposition(playback.transposition), areChordsMoved = true)
    } else {
        songAsPlayedOf(playback, preferences, isKeyShown)
    }
    return when (part) {
        SongSavePart.TEMPO -> written?.tempoAlone()
        SongSavePart.PLAYING -> written?.withoutTempo()
        SongSavePart.EVERYTHING -> written?.takeIf { it.semitones != 0 || it.capo != null || it.tempo != null }
    }
}

/** What the Tempo sheet's Save to song writes into the file: the tempo alone, null where the file's own is the one played. */
fun SongAsPlayed.tempoAlone() = tempo?.let { SongAsPlayed(semitones = 0, capo = null, tempo = it, transposition = 0, preferFlats = null) }

/**
 * What the Playing sheet's Save to song writes into the file: the chords moved and the capo, never the tempo, which is
 * the Tempo sheet's; null where both are the file's own.
 */
fun SongAsPlayed.withoutTempo() = copy(tempo = null).takeIf { it.semitones != 0 || it.capo != null }

/** The key the chords of [text] are in where it is a capo chart, whose `{key}` is the one it sounds in; null for any other. */
internal fun keyOfChordsIn(text: String) = SongKeys.capoChartKeyOf(ChordProParser.parse(text))

/** [this] as the player of the instrument named by [selectors] reads it, or as written for null. */
internal fun String.readBy(selectors: List<String>?) = if (selectors == null) this else ChordProConditionals.resolved(this, selectors)
