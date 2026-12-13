/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.tabs

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.TabPlayer

/**
 * A reader no tuning is known of, for what reads a tab's bars and the chords named over its staff with nobody to hear
 * its notes ([ChordProTabPlayback.tabsOf]): a lyric section matched to the tab it is sung over, which every reader
 * matches alike. Its tabs read no note, as a staff nothing settles.
 */
internal val UNTUNED_TAB_READER = TabPlayer(
    selectors = emptyList(),
    tuning = null,
    hidesTabs = false,
    assumedTuning = { _, _ -> null },
    stringName = { "" },
    notation = ChordNotation.STANDARD,
)
