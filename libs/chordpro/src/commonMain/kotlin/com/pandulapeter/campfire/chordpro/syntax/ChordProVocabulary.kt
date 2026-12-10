/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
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
     * The directive naming the groove a song plays (`{x_campfire_backing: boom-chuck}`), the one opening a groove of the
     * song's own (`{x_campfire_groove: name="…"}`), and the one writing each of its tracks
     * (`{x_campfire_track: kick: x . x .}`), see [com.pandulapeter.campfire.chordpro.backing.ChordProBacking] and
     * `documentation/BACKING_FORMAT.md`.
     */
    internal const val BACKING = "x_campfire_backing"
    internal const val GROOVE = "x_campfire_groove"
    internal const val BACKING_TRACK = "x_campfire_track"

    /**
     * The directive naming what a lyric section is sung over (`{x_campfire_over: Intro}`, or
     * `{x_campfire_over: name="Intro" backing="folk" times="4"}`), its attributes, and the attribute of a `{start_of_grid}` that hides
     * it (`x_campfire_hidden="true"`): stored values, see `grid/`'s `ChordProPlays`.
     */
    internal const val OVER = "x_campfire_over"
    internal const val OVER_NAME = "name"
    internal const val OVER_BACKING = "backing"
    internal const val OVER_TIMES = "times"
    internal const val HIDDEN = "x_campfire_hidden"

    /**
     * The pre-release spellings of [GROOVE] and [OVER], which the owner's own songs and grooves of the week before the
     * format shipped hold: read as the names they became ([ChordProDirectives] reads every directive name through this),
     * never written, so any line rewritten takes the released name. Stored values: never removed, never reused.
     */
    internal val preReleaseAliases = mapOf(
        "x_campfire_style" to GROOVE,
        "x_campfire_bars" to OVER,
    )

    /**
     * Whether [text] may hold the directive [name], in any case and in either spelling ([preReleaseAliases]): the cheap
     * search a reader makes before it walks a long text for it.
     */
    internal fun mayHold(text: String, name: String): Boolean =
        text.contains(name, ignoreCase = true) || preReleaseAliases.any { (alias, released) -> released == name && text.contains(alias, ignoreCase = true) }

    /** The signs that may follow a note letter: the ASCII ones a file is written with and the typographic ones it may hold. */
    internal const val ACCIDENTALS = "#b♯♭"

    /** The semitones of an octave. */
    internal const val NOTE_COUNT = 12
}
