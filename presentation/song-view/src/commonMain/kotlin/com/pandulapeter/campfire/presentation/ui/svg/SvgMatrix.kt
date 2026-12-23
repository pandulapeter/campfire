/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.svg

import androidx.compose.ui.graphics.Matrix
import com.pandulapeter.campfire.chordpro.svg.SvgTransform

/** This transform as what a path or a canvas is transformed by. */
internal fun SvgTransform.toMatrix() = Matrix().also {
    it[0, 0] = a
    it[0, 1] = b
    it[1, 0] = c
    it[1, 1] = d
    it[3, 0] = x
    it[3, 1] = y
}
