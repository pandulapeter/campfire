/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.abc.api

/**
 * One tune in the order it is heard (repeats, endings, and parts followed), every time a position from the tune's start
 * in [UNITS_PER_WHOLE_NOTE]ths of a whole note, never in seconds: the tune's own tempo changes move nothing, so the
 * caller plays it at whatever tempo it chooses.
 *
 * @param tempo Its first `Q:` in quarter notes a minute, or null where it names none in numbers.
 * @param bars Every bar heard, in order and without gaps, the first starting at 0: a pickup or a last bar shorter than
 *   the meter is short, and one longer than it (an unmarked bar line) is as written.
 * @param chords Its chord symbols as heard, in order, an annotation (`"^Fine"`) never among them.
 * @param notes Every note heard on a voice that is not percussion, a tie heard as one note, in the order heard.
 */
public data class AbcPerformedTune(
    val tempo: Float?,
    val bars: List<AbcHeardBar>,
    val chords: List<AbcHeardChord>,
    val notes: List<AbcHeardNote>,
) {

    public companion object {
        public const val UNITS_PER_WHOLE_NOTE: Int = 1536
    }
}

/** A meter of [beats] notes of 1/[beatUnit] each, a bar's length being their sum (6/8 is six eighths). */
public data class AbcMeter(val beats: Int, val beatUnit: Int) {
    public val barLength: Int get() = beats * AbcPerformedTune.UNITS_PER_WHOLE_NOTE / beatUnit
}

/**
 * A bar heard from [start], [length] long.
 *
 * @param meter The meter in force where it is written, or null where there is none to play on (`M:none`, one that cannot
 *   be read).
 * @param tempo The `Q:` it is heard at in quarter notes a minute, or null where none is written by its start in numbers: where it
 *   changes inside the bar, the one at which the bar lasts as long.
 */
public data class AbcHeardBar(val start: Int, val length: Int, val meter: AbcMeter?, val tempo: Float?)

/**
 * A chord symbol heard from [start], as written ([name], which may name no chord the caller knows), on [voice] (counted
 * from 0), over the note or rest written at [offset] in the tune as the caller passed it.
 */
public data class AbcHeardChord(val start: Int, val name: String, val voice: Int, val offset: Int)

/**
 * A note heard from [start], [length] long, at [midiNote] (60 being middle C, moved by the transposition asked for and
 * the tune's own), on [voice] (counted from 0), written at [offset] in the tune as the caller passed it.
 */
public data class AbcHeardNote(val start: Int, val length: Int, val midiNote: Int, val voice: Int, val offset: Int)
