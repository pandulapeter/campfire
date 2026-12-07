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
 * Where one written bar stands among its line's tokens: the indices of the bar lines opening and closing it, null for a
 * side the line writes none on (`G | D`), and the range of its cells, empty for an empty bar (`| |`).
 */
internal data class GridBarTokens(
    val opening: Int?,
    val cells: IntRange,
    val closing: Int?,
)
