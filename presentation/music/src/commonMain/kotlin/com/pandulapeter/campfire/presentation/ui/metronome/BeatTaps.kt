/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.platform.BeatTap

/**
 * The tap a heard beat is felt as, or null for one that is not felt: only a click that sounds is, so a backing played with
 * its clicks off is never felt (its count-in is, being clicks). A subdivision carries its beat's level, so a muted beat
 * leaves its subdivisions unfelt too.
 */
internal fun beatTapOf(beat: MetronomeBeat) = when {
    !beat.isClickSounding || beat.level == BeatLevel.MUTED -> null
    beat.isSubdivision -> BeatTap.SUBDIVISION
    beat.level == BeatLevel.ACCENT -> BeatTap.ACCENT
    else -> BeatTap.BEAT
}
