/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.musicxml

/**
 * A score as [MusicXmlReader] read it. Every length and position is in [TICKS_PER_WHOLE_NOTE]ths of a whole note, and a
 * position is counted from the start of its measure.
 *
 * @param tempo The opening tempo, the usual one where the score names only a later one, or null where it names none in numbers.
 * @param bars What every part shares of each measure; each part has as many measures.
 */
class MusicXmlScore(
    val title: String?,
    val composer: String?,
    val lyricist: String?,
    val tempo: Tempo?,
    val bars: List<Bar>,
    val parts: List<Part>,
) {

    /** The key the score sounds in at its start, whatever its transposing parts are written in. */
    val concertKey: MusicXmlKey?
        get() = parts.firstNotNullOfOrNull { part -> part.measures.firstOrNull()?.key?.let(part::concertKeyOf) }

    val meter: String? get() = bars.firstOrNull()?.meter

    /** [perMinute] beats of [beat] (a length) a minute, the number as the score writes it. */
    data class Tempo(val beat: Int, val perMinute: String) {

        /** In ticks a minute, by which two tempos counted in different beats are one. */
        val speed get() = beat * perMinute.toDouble()
    }

    /**
     * @param meter The meter that starts here as ABC writes it (`3/4`, `C|`, `none`), or null where the last one goes on.
     * @param ending The numbers of the ending that starts here (`1`, `1,2`), if any.
     * @param isEndingClosed Whether an ending closes with this measure.
     */
    class Bar(
        val length: Int,
        val isWholeMeter: Boolean,
        val meter: String?,
        val isRepeatStart: Boolean,
        val isRepeatEnd: Boolean,
        val style: Style,
        val ending: String?,
        val isEndingClosed: Boolean,
        val isSystemStart: Boolean,
    )

    enum class Style { PLAIN, DOTTED, DOUBLE, FINAL, HIDDEN }

    /**
     * @param transposition How many semitones above its written notes the part sounds.
     * @param staves The clef each staff starts with, as ABC names it; the tablature copy of a staff is left out.
     */
    class Part(val name: String?, val transposition: Int, val staves: List<Staff>, val measures: List<Measure>) {

        internal fun concertKeyOf(key: MusicXmlKey) = key.transposed(transposition)
    }

    class Staff(val number: Int, val clef: String)

    /** @param key The written key that starts here, or null where the last one goes on. */
    class Measure(
        val key: MusicXmlKey?,
        val clefs: List<ClefChange>,
        val notes: List<Note>,
        val chords: List<ChordSymbol>,
        val marks: List<Mark>,
    )

    class ClefChange(val onset: Int, val staff: Int, val clef: String)

    /** A chord symbol at concert pitch, whichever pitch its part is written at, since chords are read by whoever accompanies it. */
    class ChordSymbol(val onset: Int, val staff: Int, val name: String) {

        fun at(onset: Int) = ChordSymbol(onset, staff, name)
    }

    /** A rehearsal mark or a direction in words ([text]), a jump abc2svg has a decoration for ([decoration]), or a [tempo]. */
    data class Mark(val onset: Int, val text: String? = null, val decoration: String? = null, val tempo: Tempo? = null)

    /**
     * A note, a chord of them ([pitches]), or a rest (no pitches).
     *
     * @param length How long it sounds, 0 for a grace note.
     * @param value The length its shape shows, a tuplet's before its ratio, or null where the score names none that fits.
     */
    data class Note(
        val onset: Int,
        val length: Int,
        val value: Int?,
        val tuplet: Tuplet?,
        val pitches: List<Pitch>,
        val voice: String,
        val staff: Int,
        val isHidden: Boolean,
        val grace: Grace?,
        val beam: Beam?,
        val hasFermata: Boolean,
        val isStaccato: Boolean,
        val slurStarts: List<String>,
        val slurStops: List<String>,
        val lyrics: List<Lyric>,
    ) {
        val isRest get() = pitches.isEmpty()
        val end get() = onset + length
    }

    enum class Grace { PLAIN, SLASHED }

    enum class Beam { START, INSIDE, END }

    /** [actual] notes in the time of [normal], and whether its bracket starts or stops here. */
    class Tuplet(val actual: Int, val normal: Int, val isStart: Boolean, val isStop: Boolean)

    /**
     * @param isPercussion Whether the pitch only says where the note is drawn.
     * @param isAccidentalShown Whether the score prints an accidental here, a cautionary one included.
     */
    data class Pitch(
        val step: Char,
        val alter: Int,
        val octave: Int,
        val isTied: Boolean,
        val isPercussion: Boolean,
        val isAccidentalShown: Boolean,
    ) {
        fun isSamePitchAs(other: Pitch) = step == other.step && alter == other.alter && octave == other.octave
    }

    /** One syllable of the verse called [verse]; [isWordEnd] where no syllable of its word follows. */
    class Lyric(val verse: String, val text: String, val isWordEnd: Boolean, val isExtended: Boolean)

    companion object {
        /** Holds every note down to a 128th, two dots, and tuplets of 3, 5, 7, and 9 in whole numbers. */
        const val TICKS_PER_WHOLE_NOTE = 161_280
        const val TICKS_PER_QUARTER = TICKS_PER_WHOLE_NOTE / 4
    }
}
