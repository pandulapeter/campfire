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

/**
 * What a bar line of a grid is (`|`, `||`, `|.`, `|:`, `:|`, `:|:`), whatever volta number or strum mark is written on it.
 * A bar a line starts or ends without a bar line has a [SINGLE] one there.
 */
public enum class GridBarLineKind {
    SINGLE,
    DOUBLE,
    FINAL,
    REPEAT_START,
    REPEAT_END,
    REPEAT_BOTH,
    ;

    /** Whether the bars after this bar line are repeated from here, which `|:` and `:|:` say. */
    public val opensRepeat: Boolean get() = this == REPEAT_START || this == REPEAT_BOTH

    /** Whether the bars before this bar line are played again, which `:|` and `:|:` say. */
    public val closesRepeat: Boolean get() = this == REPEAT_END || this == REPEAT_BOTH
}
