/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.syntax.ChordProKeyValues
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.TUNE
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.TUNE_INSTRUMENT_KEY

/** Reads an `{x_campfire_tune}` line, which names what plays its tune's melody. */
internal object TuneInstrumentLines {

    /** The instrument [line] names, as written and whether Campfire plays it or not, or null where it names none. */
    fun nameOn(line: ChordProLineScanner.ScannedLine): String? =
        line.takeIf { !it.isSourceComment && it.directive?.name == TUNE }?.directive?.value?.let(::nameIn)

    /** The instrument an `{x_campfire_tune}` saying [value] names: its `instrument`, in any case, or its whole value. */
    fun nameIn(value: String): String? = ChordProKeyValues.read(value, TUNE_INSTRUMENT_KEY)
        .entries.lastOrNull { it.key.equals(TUNE_INSTRUMENT_KEY, ignoreCase = true) }?.value?.trim()?.takeIf { it.isNotEmpty() }

    /** The melodic instrument [name] names, or null for a drum and for one Campfire does not play. */
    fun instrumentOf(name: String): BackingInstrument? = BackingInstrument.of(name)?.takeIf { !it.isDrum }
}
