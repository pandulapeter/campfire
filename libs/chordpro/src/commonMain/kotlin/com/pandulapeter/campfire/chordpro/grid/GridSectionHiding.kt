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

import com.pandulapeter.campfire.chordpro.syntax.ChordProKeyValues
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * `x_campfire_hidden="true"` on a `{start_of_grid}`, read and written: a grid that is a progression a lyric section is sung
 * over, neither drawn nor played at its own place. Absent where it is shown; any other value is shown, so an older
 * reader and another program, which draw it, lose nothing.
 */
internal object GridSectionHiding {

    private const val ATTRIBUTE = ChordProVocabulary.HIDDEN
    private const val TRUE = "true"
    private const val SHAPE = "shape"

    /** Whether the start line's [value] hides its grid. */
    fun isHidden(value: String?): Boolean {
        val trimmed = value?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        if (!trimmed.contains(ATTRIBUTE, ignoreCase = true)) return false
        return ChordProKeyValues.read(trimmed, SHAPE)[ATTRIBUTE]?.trim()?.equals(TRUE, ignoreCase = true) == true
    }

    /** The start directive [name] (as written) with [value] (as written) hiding its grid, or showing it, every other attribute kept. */
    fun directiveOf(name: String, value: String?, isHidden: Boolean): String =
        GridSectionGrooves.withAttribute(name, value, ATTRIBUTE, if (isHidden) "\"$TRUE\"" else null)
}
