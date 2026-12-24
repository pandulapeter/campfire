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

import androidx.compose.ui.graphics.Color
import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame

/**
 * What a page of the audience screen is written in: the [words] sung, the [dim] rest of them, and the [accent] of the chords and the headings.
 *
 * @param resting How much of a section is seen while another one is played: still read from the back of the room, since
 *   singers look ahead. Faint words stand out from white less than from black.
 */
internal class AudienceColors(val words: Color, val dim: Color, val accent: Color, val resting: Float)

/** The colors of [frame]'s page. Its accent was picked for its background by whoever sent it. */
internal fun audienceColorsOf(frame: AudienceFrame) = Color(0xFF000000 or frame.accentColor.toLong()).let { accent ->
    if (frame.isLight) {
        AudienceColors(words = Color.Black, dim = Color(0xFF595959), accent = accent, resting = 0.55f)
    } else {
        AudienceColors(words = Color.White, dim = Color(0xFFB4B4B4), accent = accent, resting = 0.5f)
    }
}
