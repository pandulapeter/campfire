/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro

import kotlin.math.roundToInt

/**
 * Reads the value of `{tempo}`, which ChordPro documents as beats per minute but which people write every way a
 * score does: `120`, `120 bpm`, `♩ = 96`, `97.5`. The first number in it counts, rounded to a whole one; a value with
 * no number, or one that is not positive, is no tempo. Holding it within what a metronome plays is the caller's, since
 * the page shows what the file says.
 */
public object ChordProTempo {

    /** What a song naming no tempo is played at: the metronome's own (`MetronomePattern.DEFAULT_BPM`), which this module cannot depend on. */
    internal const val UNNAMED = 120

    private val NUMBER = Regex("""\d+(?:[.,]\d+)?""")

    public fun parse(text: String?): Int? {
        val number = NUMBER.find(text ?: return null)?.value ?: return null
        return number.replace(',', '.').toDoubleOrNull()?.roundToInt()?.takeIf { it > 0 }
    }

    /**
     * The `{tempo}` of a score's tempo mark, [perMinute] notes of [beat] a minute, a fraction of a whole note (a quarter
     * is 0.25): counted in the beats of [time], the `{time}` written beside it, as the metronome counts them, and rounded
     * to a whole one. The number stays as written where the mark counts in those beats already, where the beat's length is
     * not known (null), or where [time] is no signature. Null where there is no tempo in it.
     */
    public fun inBeatsOf(time: String?, perMinute: String, beat: Double?): String? {
        val written = perMinute.takeIf { parse(it) != null } ?: return null
        val unit = ChordProTime.parse(time)?.second
        if (beat == null || unit == null || beat * unit == 1.0) return written
        val number = NUMBER.find(written)?.value?.replace(',', '.')?.toDoubleOrNull() ?: return null
        return (number * beat * unit).roundToInt().takeIf { it > 0 }?.toString()
    }
}
