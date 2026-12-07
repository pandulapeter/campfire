/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.backing

import com.pandulapeter.campfire.chordpro.ChordProTime
import com.pandulapeter.campfire.chordpro.edit.ChordProDirectiveValues

/**
 * What a [BackingStyle] becomes once written, see [BackingStyle.normalized]: each rule takes away what the line it is
 * written on could not hold, or would read back as something else.
 */
internal object BackingNormalization {

    private const val COMMENT = '#'

    fun style(style: BackingStyle): BackingStyle {
        val isReadableTime = ChordProTime.parse("${style.beats}/${style.unit}") == style.beats to style.unit
        return BackingStyle(
            name = name(style.name),
            tracks = style.tracks.mapNotNull(::track),
            beats = if (isReadableTime) style.beats else BackingStyle.DEFAULT_BEATS,
            unit = if (isReadableTime) style.unit else BackingStyle.DEFAULT_UNIT,
        )
    }

    /**
     * A style's name as its `name` attribute and the `{x_campfire_backing}` line naming it hold it: one directive's value,
     * trimmed, in quotes of one kind, so a name with both loses its double ones. Brackets are dropped too, so that the
     * name never holds what a ChordPro reader takes for a chord.
     */
    fun name(name: String): String {
        val typed = ChordProDirectiveValues.typed(name).filterNot { it == '[' || it == ']' }
        return (if ('"' in typed && '\'' in typed) typed.filterNot { it == '"' } else typed).trim()
    }

    /**
     * A track as its line reads back: its header (name and instrument) is words before the one colon, the last of them
     * the instrument, none opening with `#` (a line that would be no track); a track left with no word is none.
     */
    private fun track(track: BackingTrack): BackingTrack? {
        val header = listOfNotNull(track.name, track.instrument).joinToString(" ").filterNot { it == ':' }
        val words = ChordProDirectiveValues.name(header)?.trimStart { it == COMMENT || it.isWhitespace() }?.split(' ')?.filter { it.isNotEmpty() }
        if (words.isNullOrEmpty()) return null
        return BackingTrack(
            name = words.dropLast(1).joinToString(" ").takeIf { it.isNotEmpty() },
            instrument = words.last(),
            pattern = when (val pattern = track.pattern) {
                BackingPattern.Strum -> pattern
                is BackingPattern.Steps -> BackingPattern.Steps(pattern.bars.filter { it.isNotEmpty() })
            },
        )
    }
}
