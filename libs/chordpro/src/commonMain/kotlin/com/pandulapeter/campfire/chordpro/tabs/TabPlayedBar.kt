/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.tabs

import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.chordpro.model.TabTuning

/**
 * One bar of a tab as it is heard, see [ChordProTabPlayback]: the span between two bar lines of a system, lasting one bar
 * of the tab's time signature whatever its width, its notes at the [moments] its columns put them on.
 *
 * Where it is written, for lighting it and marking it: [lines] are its system's staff lines, as indices among the lines of
 * its tab environment (every line of it the parser gave, blank lines not counted, directives and comments being no
 * lines), and [columns] its columns on them, between its bar lines (and the colons of a repeat sign), the columns of the
 * text as written. The drawn tab is moved to the reader's strings and cut into rows, which keeps every bar and moment in
 * order, so the bar heard *k* is the bar drawn *k*.
 *
 * @property system The index of its system among the tab's, and [bar] its index among the system's bars.
 * @property steps How many even steps the bar is read in, a division the meter offers: a moment's [TabMoment.step] over
 *   it is where in the bar it is heard. For a bar no lattice reads, its column count, which only its chord names go by.
 * @property moments Where a note starts, in order, none for an unreadable bar.
 * @property chords The chords named over the staff as the band hears them under this bar, a cell a step
 *   ([GridPlayedBar.cells] is [steps]), its [GridPlayedBar.line] the first of [lines] and its [GridPlayedBar.bar] [bar]:
 *   what a play's bars are for a tab, read by the backing as a grid's.
 * @property tuning The strings of its system as it is written, or null where nothing settles them: its notes are then
 *   none, since nothing says what they sound.
 * @property silences Why its notes stay silent, what they are ([tuning] null) before when they play, none where they
 *   sound; a silent bar keeps its length and its chords.
 * @property keyChange The semitones a `{transpose}` after the song has begun moves it by where it is written
 *   ([com.pandulapeter.campfire.chordpro.model.ChordProBlock.Transpose]), in neither its notes nor its [chords], which are
 *   as written: whoever plays them adds it ([PlayableTab.withChordsMovedBy]).
 */
public data class TabPlayedBar(
    val system: Int,
    val bar: Int,
    val lines: IntRange,
    val columns: IntRange,
    val steps: Int,
    val moments: List<TabMoment>,
    val chords: GridPlayedBar,
    val tuning: TabTuning?,
    val silences: List<TabSilence>,
    val keyChange: Int = 0,
) {

    /** Whether its columns settle when each note is played. */
    val isReadable: Boolean get() = silences.all { it == TabSilence.STRING_COUNT || it == TabSilence.STRING_NAMES }
}

/**
 * The fret numbers of a bar played together, starting at [columns] (one, but for a chord whose fret numbers of one and two
 * digits are aligned to the right, `10` over `-8`), [step] steps of [TabPlayedBar.steps] into the bar (an exact
 * fraction of it), and the notes struck or sounded there. A harmonic or a ghost note alone makes a moment with no notes,
 * since it still stands where the time is read.
 */
public data class TabMoment(val step: Int, val columns: List<Int>, val notes: List<TabNote>) {

    /** The first of its [columns], which its time is read by. */
    val column: Int get() = columns.first()
}

/**
 * One note of a [TabMoment]: on the staff line [string] from the top (0 the top line, the highest string), at [fret],
 * sounding [pitch] (the MIDI note of its system's tuning as written plus the fret: frets count from the capo, which moves it
 * as it moves the song). [isLegato] for a hammer-on, a pull-off, a slide's target, and a bend's or release's target, which
 * are sounded softer at their own moment, with no glide. A muted `x`, a harmonic (`<12>`), and a ghost note (`(5)`) are no
 * note.
 */
public data class TabNote(val string: Int, val fret: Int, val pitch: Int, val isLegato: Boolean)
