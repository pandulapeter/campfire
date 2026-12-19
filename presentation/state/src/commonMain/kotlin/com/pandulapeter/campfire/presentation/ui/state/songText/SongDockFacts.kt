/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.songText

import androidx.compose.ui.unit.Dp

/**
 * What a song read gave song details' dock ([SongTextStore.dockFacts]): whether it has a chord diagram to draw
 * ([hasChords]), a scale to suggest ([hasScales]), and a backing to play ([hasBacking]), every section of it
 * ([isBackingWhole]), and how wide its scale chips were in one line when last measured ([scalesWidth]), the dock's guess on a song's first frame until its page says, each null until a page drawing it has
 * said.
 */
data class SongDockFacts(
    val hasChords: Boolean? = null,
    val hasScales: Boolean? = null,
    val hasBacking: Boolean? = null,
    val isBackingWhole: Boolean? = null,
    val scalesWidth: Dp? = null,
)
