/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chords.model

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.voicings.ChordProDefinitions
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.voicings.ChordVoicings
import com.pandulapeter.campfire.chordpro.model.Chord
import com.pandulapeter.campfire.chordpro.model.ChordDefinition
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.model.ChordVoicing

/**
 * A chord of a song as its Chords section lists it.
 *
 * @property name The chord as the page names it, transposed and in the reader's notation: the chord that sounds, or the
 *   shape fingered above the capo where the page names the shapes ([nameCapo], see [namedAsShapes]).
 * @property chord The notes the page's name stands for, the chord that sounds, which its sheet's notes and scales are of.
 * @property shapeChord The chord the diagram's shape is fingered as above the [capo]: [chord] moved down by it (an A
 *   is a G shape at the second fret), the one a shape is looked up, picked, and stored for.
 * @property capo The fret the shape is played above, which its diagram draws it at (see `SongPlayback.shapeCapoFor`).
 * @property letterName The page's chord in letters where the page counts it as a step of the key, which the cell names
 *   after it too: a `6-` says nothing about the shape under it to a player who has not counted the key out yet.
 * @property spelling The chord the notes are spelled from, in the standard notation; null where the name says nothing
 *   about them, being only the one a song's definition goes by (`G*`, `Dopen`).
 * @property degree The step of the song's key the chord stands on, in Roman numerals, which the cell names after it where
 *   the page names chords by their letters (see [withDegrees]); null where it names none.
 * @property keyName The key the chord is first played in, as the page names it (`A♭`), which the Chords section heads the
 *   chord's group with where the song's chords are in more than one key (see [groupedByKey]); null where they are not.
 * @property defaultShape The shape [shapeChord] is shown with where nothing else says how it is played, or null while
 *   [isShapePending].
 * @property definition The shape the song itself gives the chord on the instrument, where it gives one that is drawn,
 *   moved to be fingered above the [capo], see [songChordsOf].
 * @property undrawnDefinition The shape the song gives the chord where the tuning does not draw it
 *   ([ChordTuning.drawsDefinitions]): a standard tuning shape, which the chord's sheet says is there and offers to show.
 * @property isShapePending The default shape has not been looked for yet, see [songChordsOf]'s `searchesShapes`; drawn
 *   as the empty frame until it has.
 * @property nameCapo The semitones [name], [letterName], and [keyName] are below [chord]: the capo where the page names
 *   the shapes fingered above it (`SongPlayback.nameCapoFor`), else 0.
 */
@Immutable
data class SongChord(
    val name: String,
    val chord: Chord,
    val shapeChord: Chord = chord,
    val capo: Int = 0,
    val letterName: String? = null,
    val spelling: String? = null,
    val degree: String? = null,
    val keyName: String? = null,
    val defaultShape: ChordVoicing? = null,
    val definition: ChordDefinition? = null,
    val undrawnDefinition: ChordDefinition? = null,
    val isShapePending: Boolean = false,
    val nameCapo: Int = 0,
)

/**
 * The chords of [song], which is already transposed but still in the standard notation, each once by the name the page
 * shows in [notation] for the one it is first written with, however else the song spells it, and in the order they are
 * first played, as the song's Chords section lists them. Annotations, `N.C.` and anything else [ChordProChords] does
 * not read are not chords, except for a name the song itself defines a shape under, which stands for the notes of that
 * shape (see [chordOfShape]) and is moved by a transposition without being renamed, as it is in the lyrics. A song of more than [MAX_SONG_CHORDS] chords is a songbook rather than a song, and gets none:
 * a section of fifty diagrams would be a page of its own before the first line.
 *
 * The chords are read before the notation is applied rather than out of what the page shows, since in a numbering a step
 * of the key says nothing about the notes without the stretch of the song it stands in; a chord played on both sides of
 * a modulation is one diagram, named by the step it is first played on.
 *
 * A chord is matched to the song's definition for the instrument by its name, which the transposition renames the
 * definition to as well, or else by the notes the two names stand for. A definition as the file writes it is drawn
 * whatever it asks of a hand, since asking for the unusual is what one is for; one a transposition moved only while a
 * hand can hold it, in the octave the move chose for exactly that, and otherwise the chord is drawn as if the song gave
 * it no shape. A definition is a shape in standard tuning, so in a tuning whose shapes are not the standard ones it is
 * not drawn either, and is only kept as [SongChord.undrawnDefinition].
 *
 * Without [searchesShapes] a chord whose default shape only the search finds is left [SongChord.isShapePending], for
 * [withSearchedShapes] to fill in away from the main thread: what builds a page in a frame cannot wait for a search.
 *
 * The song is the one that sounds, and every shape is fingered above [capo] (see [SongChord.shapeChord]): a definition is
 * moved down the neck by it as a transposition moves one, so that whatever capo is played the file's own shapes come
 * back to where it wrote them, moved by the reader's transposition alone (and, where a capo put on keeps the key, by the
 * frets it is from the file's, kept only where a hand can hold the result, as for a transposition), and the app's and the
 * player's shapes are those of the chord moved down by it.
 *
 * [inferredKey] is the key the page counts a numbering from where the file names none (`SongRenderer.movedKey`).
 * [moreChords] are names in the standard notation listed after the song's own, as they are, for a player of chords it
 * writes nowhere.
 */
fun songChordsOf(
    song: ChordProSong,
    notation: ChordNotation,
    tuning: ChordTuning,
    searchesShapes: Boolean = true,
    capo: Int = 0,
    inferredKey: String? = null,
    moreChords: Set<String> = emptySet(),
): List<SongChord> {
    val songNames = ChordProNotation.shownNames(song, notation, fallbackKey = inferredKey)
    val shownNames = songNames + moreChords.filterNot(songNames::containsKey).associateWith { it }
    val definitions = song.metadata.definitions.filter { it.instrument == tuning.instrument }.map(ChordProDefinitions::sounding)
    fun definitionOf(name: String, chord: Chord) =
        (definitions.lastOrNull { it.name == name } ?: definitions.lastOrNull { ChordProChords.parse(it.name) == chord })
            ?.let { written -> ChordProDefinitions.transposed(written, -capo) { shapeName -> shapeName } }
            ?.takeIf { it.movedBy == 0 || (it.voicing as? ChordVoicing.Fretted)?.frets?.let(ChordVoicings::isHoldable) != false }
    // One chord written two ways - (G) and G, a and Am, A# and Bb - is one diagram, under the name it is first written
    // with, unless the song defines the two spellings differently.
    val entries = shownNames.keys
        .mapNotNull { name ->
            (ChordProChords.parse(name) ?: definitions.lastOrNull { it.name == name }?.let(::chordOfShape))
                ?.let { chord -> Triple(name, chord, definitionOf(name, chord)) }
        }
        .distinctBy { (_, chord, definition) -> chord to definition?.let { it.voicing to it.movedBy } }
    if (entries.size > MAX_SONG_CHORDS) return emptyList()
    return entries.map { (name, chord, written) ->
        val definition = written?.takeIf { tuning.drawsDefinitions }
        val shapeChord = chord.movedBy(-capo)
        val isShapePending = definition == null && !searchesShapes && ChordVoicings.needsSearch(shapeChord, tuning)
        SongChord(
            name = ChordProNotation.withAccidentalSigns(shownNames.getValue(name)),
            chord = chord,
            shapeChord = shapeChord,
            capo = capo,
            letterName = name.takeIf { notation.isNumbering && shownNames[name] != name }?.let(ChordProNotation::withAccidentalSigns),
            spelling = name.takeIf { ChordProChords.parse(it) != null },
            defaultShape = if (definition == null && !isShapePending) ChordVoicings.default(shapeChord, tuning) else null,
            definition = definition,
            undrawnDefinition = written?.takeIf { definition == null },
            isShapePending = isShapePending,
        )
    }
}

/** The notes [definition] sounds, counted from the lowest, or null where it sounds none. */
private fun chordOfShape(definition: ChordDefinition): Chord? {
    val notes = when (val voicing = definition.voicing) {
        is ChordVoicing.Fretted -> voicing.frets.zip(definition.instrument.tuning) { fret, openNote -> fret?.plus(openNote) }.filterNotNull()
        is ChordVoicing.Keys -> listOfNotNull(voicing.bass) + voicing.notes
    }
    val root = notes.minOrNull() ?: return null
    return Chord(root = root.mod(12), intervals = notes.map { (it - root).mod(12) }.distinct().sorted())
}

/**
 * [this], collected from the song that sounds, named as the page names its chords where those are the shapes fingered
 * above a capo of [nameCapo] frets: each by the name [namedSong] (the same song moved down by [nameCapo], still in the
 * standard notation) first writes its shape with, in [notation], a numbering counting from [inferredKey] where the song
 * names no key. Everything else stays the sounding chord's: its notes, its shape, its degree, and the scales its sheet
 * offers, so only the names move. Unchanged where [nameCapo] is 0.
 */
fun List<SongChord>.namedAsShapes(namedSong: ChordProSong, notation: ChordNotation, nameCapo: Int, inferredKey: String? = null): List<SongChord> {
    if (nameCapo == 0 || isEmpty()) return this
    val shownNames = ChordProNotation.shownNames(namedSong, notation, fallbackKey = inferredKey)
    // Matched by the notes rather than by the spelling, which the move down may well have changed (A# and Bb).
    val spellings = shownNames.keys.mapNotNull { name -> ChordProChords.parse(name)?.let { it to name } }.distinctBy { it.first }.toMap()
    return map { chord ->
        if (chord.spelling == null) return@map chord
        val spelling = spellings[chord.chord.movedBy(-nameCapo)] ?: return@map chord
        val shownName = shownNames.getValue(spelling)
        chord.copy(
            name = ChordProNotation.withAccidentalSigns(shownName),
            letterName = spelling.takeIf { notation.isNumbering && shownName != spelling }?.let(ChordProNotation::withAccidentalSigns),
            nameCapo = nameCapo,
        )
    }
}

/** [this] with the shapes [songChordsOf] left to be looked for filled in: the search, so never on the main thread. */
fun List<SongChord>.withSearchedShapes(tuning: ChordTuning) = if (none { it.isShapePending }) {
    this
} else {
    map { if (it.isShapePending) it.copy(defaultShape = ChordVoicings.default(it.shapeChord, tuning), isShapePending = false) else it }
}

/** The chord or key [this] spells, in the standard notation, moved down by [semitones]: the shape a capo of that many frets plays it with. */
fun String.movedDownBy(semitones: Int) =
    if (semitones == 0) this else ChordProTransposer.transposeText("[$this]", -semitones).removeSurrounding("[", "]")

/** [this] moved by [semitones], its root and bass with it: what a capo makes of a chord's shape. */
fun Chord.movedBy(semitones: Int) = if (semitones.mod(12) == 0) {
    this
} else {
    copy(root = (root + semitones).mod(12), bass = bass?.let { (it + semitones).mod(12) })
}

/**
 * [this] with each chord's [SongChord.degree] counted against the key it is in ([keys]), keys in the standard notation
 * in the frame the chords are in, the way [ChordNotation.ROMAN] writes it (`V7`, `♭VII`, `V/7`): every chord against the
 * key in force where it is first played (the home's, or the one a key change moved to), a chord off that key's scale by
 * its chromatic step rather than as an applied chord, since the label says where a chord stands, not what it leads to.
 * None where [keys] is null or no note, and none in a numbering, whose cells already name the step first.
 */
fun List<SongChord>.withDegrees(keys: ChordKeys?, notation: ChordNotation): List<SongChord> {
    if (keys == null || notation.isNumbering) return this
    return map { chord ->
        val degree = chord.spelling?.let { ChordProNotation.romanNumeral(it, keys.of(it)) } ?: return@map chord
        chord.copy(degree = ChordProNotation.withAccidentalSigns(degree))
    }
}

/**
 * [this] grouped by the key each chord is first played in ([keys]): the home key's first, then each other key in the
 * order the song reaches it, every chord named by its key ([SongChord.keyName], in [notation]), so that the Chords
 * section heads every group with its key, the home's too. Within a group the chords keep the order they are first played
 * in. Unchanged where the chords are all in one key, which needs no heading. Where the page names the shapes fingered
 * above a capo ([nameCapo], see [namedAsShapes]), each key is named as the key its shapes are in, as the page's key change
 * lines name it.
 */
fun List<SongChord>.groupedByKey(keys: ChordKeys?, notation: ChordNotation, nameCapo: Int = 0): List<SongChord> {
    if (keys == null) return this
    val keyOfChord = map { chord -> keys.of(chord.spelling ?: chord.name) }
    if (keyOfChord.distinct().size < 2) return this
    fun nameOf(key: String) = ChordProNotation.withAccidentalSigns(ChordProNotation.shownName(key.movedDownBy(nameCapo), notation))
    val named = mapIndexed { index, chord -> chord.copy(keyName = nameOf(keyOfChord[index])) }
    val homeName = nameOf(keys.home)
    return named.filter { it.keyName == homeName } + named.filter { it.keyName != homeName }.groupBy { it.keyName }.values.flatten()
}

/**
 * Whether [song] has the chords [songChordsOf] would list on an instrument with shapes: at least one, and no more than
 * [MAX_SONG_CHORDS]. Asked where there is no tuning to collect them for, so that the Chords section is there for the
 * same songs whatever the instrument.
 */
fun hasSongChords(song: ChordProSong, notation: ChordNotation, inferredKey: String? = null): Boolean {
    val definedNames = song.metadata.definitions.mapTo(mutableSetOf()) { it.name }
    val chords = ChordProNotation.shownNames(song, notation, fallbackKey = inferredKey).keys
        .mapNotNull { name -> ChordProChords.parse(name) ?: name.takeIf { it in definedNames } }
        .distinct()
    return chords.isNotEmpty() && chords.size <= MAX_SONG_CHORDS
}

const val MAX_SONG_CHORDS = 48
