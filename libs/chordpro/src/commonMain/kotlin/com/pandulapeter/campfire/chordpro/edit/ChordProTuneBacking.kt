/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.backing.BackingEdit
import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.StyleLines
import com.pandulapeter.campfire.chordpro.grid.ChordProTunes
import com.pandulapeter.campfire.chordpro.grid.TuneEnvironmentSpan
import com.pandulapeter.campfire.chordpro.grid.TuneInstrumentLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.TUNE
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.TUNE_INSTRUMENT_KEY

/** What plays an ABC tune's melody, written inside its block: `{x_campfire_tune: instrument="organ"}`. */
public object ChordProTuneBacking {

    /**
     * [text] with the melody of the tune [environment] ([ChordProTunes.tunesOf]) played on [instrument], a melodic one: its
     * instrument line rewritten where it stands, or a new one written after its style line, else as the first line of its
     * block; taken out for [ChordProTunes.DEFAULT_INSTRUMENT], which plays a tune naming none. Any other attribute of the
     * line is kept. Unchanged where the text holds no such tune.
     */
    public fun withTuneInstrument(text: String, environment: Int, instrument: BackingInstrument): String {
        val span = TuneEnvironmentSpan.spansOf(text).getOrNull(environment) ?: return text
        val styleLine = span.directives.firstOrNull(StyleLines::isStyleLine)
        val edit = BackingEdit()
        instrumentLines.write(
            edit = edit,
            directives = span.directives,
            value = instrument.id.takeIf { instrument != ChordProTunes.DEFAULT_INSTRUMENT },
            insertAt = styleLine?.let { it.index + it.writtenLines.size } ?: (span.start + span.startLineCount),
        )
        return edit.applyTo(text)
    }

    private val instrumentLines = AttributeLines(name = TUNE, key = TUNE_INSTRUMENT_KEY) { TuneInstrumentLines.nameOn(it)?.lowercase() }
}
