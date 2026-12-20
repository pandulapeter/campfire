/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.controls.key

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * The density the bars write a song's key at, in a key chip ([KeyChipContent]) and after the artist in song details, the
 * system's text size capped at [MAX_KEY_FONT_SCALE]: past it the chip would take the title's room in a narrow bar, and
 * the key would be cut short, "Key of F…" naming another one.
 */
@Composable
fun appBarKeyDensity(): Density {
    val density = LocalDensity.current
    return if (density.fontScale <= MAX_KEY_FONT_SCALE) density else Density(density = density.density, fontScale = MAX_KEY_FONT_SCALE)
}

private const val MAX_KEY_FONT_SCALE = 1.3f
