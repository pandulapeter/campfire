/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.model

/**
 * A stroke of a strum row, as ChordPro writes it: a direction (`d` or `dn`, `u` or `up`), then how the strings are struck
 * ([Kind]: `a`, `x`, or `s`), then `+` for an accent. A bare `x` strums nothing, the strings muted: [direction] null.
 */
public data class GridStroke(
    val direction: Direction?,
    val kind: Kind = Kind.PLAIN,
    val isAccent: Boolean = false,
) {
    public enum class Direction { DOWN, UP }

    /** A strum, the strings rolled one by one (an arpeggio), struck under a damping hand, or damped at once (staccato). */
    public enum class Kind { PLAIN, ARPEGGIO, MUTED, STACCATO }

    public companion object {
        public val DOWN: GridStroke = GridStroke(Direction.DOWN)
        public val UP: GridStroke = GridStroke(Direction.UP)

        /** A bare `x`: nothing strummed, the strings muted. */
        public val MUTED: GridStroke = GridStroke(direction = null, kind = Kind.MUTED)
    }
}
