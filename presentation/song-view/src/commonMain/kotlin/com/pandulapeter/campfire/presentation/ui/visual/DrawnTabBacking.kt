/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.songView.BackingHearingOf
import com.pandulapeter.campfire.presentation.ui.songView.GridBacking

/**
 * The backing a tab drawn under its row ([VisualDrawnContent]) is lit by: the page's [backing] heard in the tab
 * [environment] alone, renamed to the drawing's own (the only tab of the small song it draws, environment 0), and
 * nothing else of it: no chip (no style named), no bar of a grid, no line sung, no dimming. Its systems are the tab's own
 * from the first, since only a run starting the tab is drawn so (`VisualDrawnContents`).
 */
internal fun drawnTabBackingOf(backing: GridBacking, environment: Int) = GridBacking(
    playStateOf = { BackingPlayState.Stopped },
    heardBars = emptyList(),
    hearing = BackingHearingOf(
        beat = backing::heardBeat,
        tab = { backing.heardTab()?.takeIf { it.environment == environment }?.copy(environment = 0) },
    ),
    progressOf = { _, _ -> null },
    styleOf = { null },
    isPressedBySpace = { false },
    isPlayable = { false },
    onPlayStop = {},
    onStyleSelected = null,
)
