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

import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_backing
import com.pandulapeter.campfire.presentation.resources.ic_calendar
import com.pandulapeter.campfire.presentation.resources.ic_chords
import com.pandulapeter.campfire.presentation.resources.ic_clock
import com.pandulapeter.campfire.presentation.resources.ic_cloud
import com.pandulapeter.campfire.presentation.resources.ic_import
import com.pandulapeter.campfire.presentation.resources.ic_next
import com.pandulapeter.campfire.presentation.resources.ic_tap_tempo
import com.pandulapeter.campfire.presentation.resources.ic_tuner

/** The icons of every listing image's chips, by the image's id, in the order of their texts in `screenshot-texts`. */
internal val listingChipIcons = mapOf(
    "song" to listOf(Res.drawable.ic_next),
    "backing" to listOf(Res.drawable.ic_backing),
    "setlists" to listOf(Res.drawable.ic_clock, Res.drawable.ic_calendar),
    "chords-scales" to listOf(Res.drawable.ic_chords),
    "editor" to listOf(Res.drawable.ic_chords),
    "metronome-tuner" to listOf(Res.drawable.ic_tap_tempo, Res.drawable.ic_tuner),
    "import-export" to listOf(Res.drawable.ic_import),
    "library" to listOf(Res.drawable.ic_cloud),
)
