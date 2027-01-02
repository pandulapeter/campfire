/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.syntax

/** The ChordPro words and characters several objects of this module read, spelled once. */
public object ChordProVocabulary {

    /** What a source comment line starts with, outside an environment handed to another program. */
    internal const val SOURCE_COMMENT = "#"

    /** What a bracket's content starts with where it is an annotation rather than a chord (`[*softly]`). */
    public const val ANNOTATION_MARKER: String = "*"

    internal const val BRACKET_OPEN = '['
    internal const val BRACKET_CLOSE = ']'

    /** The prefix of a custom directive's name (`{x_source: …}`). */
    internal const val CUSTOM_PREFIX = "x_"

    /** The prefix of every directive of Campfire's own, a later version's too. */
    internal const val CAMPFIRE_PREFIX = "x_campfire_"

    internal const val META = "meta"
    /** The name of the directive giving a song its key (`{key: Am}`). */
    public const val KEY: String = "key"
    internal const val TRANSPOSE = "transpose"
    internal const val TEMPO = "tempo"
    internal const val TIME = "time"

    /** The directive colouring the chords from where it stands on (`{chordcolour: red}`); empty, back to the reader's. */
    internal const val CHORD_COLOUR = "chordcolour"

    /** The directive colouring the words of the lyrics from where it stands on (`{textcolour: red}`), as [CHORD_COLOUR] does. */
    internal const val TEXT_COLOUR = "textcolour"

    /** The environments whose lines are tablature and a chord grid, by the name they are opened with. */
    internal const val TAB = "tab"
    internal const val GRID = "grid"

    /** The environment of a tune in ABC notation, which the app draws as staff notation. */
    internal const val ABC = "abc"

    /**
     * The directive naming the style to play (`{x_campfire_style: boom-chuck}`: the song's among the lines it opens
     * with, a section's inside its block), the ones opening and closing a style block of the song's own
     * (`{x_campfire_start_of_style: label="…"}` … `{x_campfire_end_of_style}`), and the ones writing each of its tracks
     * (`{x_campfire_track: kick: x . x .}`) and fills (`{x_campfire_fill: kick: x x X X}`), see
     * [com.pandulapeter.campfire.chordpro.backing.ChordProBacking] and `documentation/BACKING_FORMAT.md`.
     */
    internal const val STYLE = "x_campfire_style"
    internal const val STYLE_START = "x_campfire_start_of_style"
    internal const val STYLE_END = "x_campfire_end_of_style"
    internal const val BACKING_TRACK = "x_campfire_track"
    internal const val BACKING_FILL = "x_campfire_fill"

    /**
     * The directive naming what a lyric section is sung over (`{x_campfire_over: Intro}`, or
     * `{x_campfire_over: label="Intro" times="4"}`), its attributes, and the line inside a grid's block that hides it
     * (`{x_campfire_hidden}`): stored values, see `grid/`'s `ChordProPlays`.
     */
    internal const val OVER = "x_campfire_over"
    internal const val OVER_LABEL = "label"
    internal const val OVER_TIMES = "times"
    internal const val HIDDEN = "x_campfire_hidden"

    /**
     * The directive inside a tab's block that leaves it out of the song's order (`{x_campfire_tab: play="false"}`), and
     * its attribute: stored values, see `tabs/`'s `ChordProTabPlayback`.
     */
    internal const val TAB_PLAY = "x_campfire_tab"
    internal const val TAB_PLAY_KEY = "play"

    /**
     * The directive inside a tune's block that names what plays its melody (`{x_campfire_tune: instrument="organ"}`), and
     * its attribute: stored values, see `grid/`'s `ChordProTunes.instrumentsOf`.
     */
    internal const val TUNE = "x_campfire_tune"
    internal const val TUNE_INSTRUMENT_KEY = "instrument"

    /** The directive holding a stroke drawn on the line of lyrics, or the tab, grid, or notation, below it: a stored value, see [LyricMarkDirectives]. */
    internal const val MARK = "x_campfire_mark"

    /** The directive naming the features a song needs its reader to know: a stored value, see [com.pandulapeter.campfire.chordpro.ChordProRequirements]. */
    internal const val REQUIRES = "x_campfire_requires"

    /**
     * Whether [text] may hold a directive whose name starts with [name], in any case: the cheap search a reader makes before
     * it walks a long text for it, several of them for every file of a library scan. Only what follows a brace is compared,
     * past what a directive may have between the two: whitespace, and the backslash of one going on in the next line.
     */
    internal fun mayHold(text: String, name: String): Boolean {
        var brace = text.indexOf('{')
        while (brace >= 0) {
            var start = brace + 1
            while (start < text.length && (text[start].isWhitespace() || text[start] == ChordProContinuations.MARKER)) start++
            if (text.startsWith(name, start, ignoreCase = true)) return true
            brace = text.indexOf('{', start)
        }
        return false
    }

    /** The signs that may follow a note letter: the ASCII ones a file is written with and the typographic ones it may hold. */
    internal const val ACCIDENTALS = "#b♯♭"

    /** The semitones of an octave. */
    internal const val NOTE_COUNT = 12
}
