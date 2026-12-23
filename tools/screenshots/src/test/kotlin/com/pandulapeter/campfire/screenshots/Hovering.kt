/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.performMouseInput

/** Moves the mouse onto this node and rests it there, in two moves: a control that slid under a mouse at rest gets one. */
internal fun SemanticsNodeInteraction.hover() = performMouseInput {
    enter(center)
    moveBy(Offset(2f, 0f))
}
