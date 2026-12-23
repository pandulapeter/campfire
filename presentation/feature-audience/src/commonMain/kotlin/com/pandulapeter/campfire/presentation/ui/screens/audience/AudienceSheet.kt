/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.audience

import androidx.compose.ui.graphics.drawscope.DrawScope

/** What is on the audience screen at one time, set and placed, so that drawing it, and fading it, lays nothing out. */
internal interface AudienceSheet {

    /** The size its words are set in, in pixels. */
    val textSize: Float

    fun DrawScope.draw(alpha: Float)
}
