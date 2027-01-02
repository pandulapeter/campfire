/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.campfire.presentation.ui.components.LocalSettledContentEdges
import com.pandulapeter.campfire.presentation.ui.components.contentEdges

/**
 * What the song details screen keeps clear of but for its top, which its app bar covers. Nothing on it is typed into, so its
 * padding does not follow the keyboard: the one a dialog opened from its header brings up would otherwise reflow the lyrics
 * behind that dialog, into more columns and back, and lift the setlist's pager bar, on every frame of its slide in and out.
 */
@Composable
internal fun songDetailsContentPadding(layoutDirection: LayoutDirection): PaddingValues {
    val edges = (LocalSettledContentEdges.current ?: WindowInsets.contentEdges).asPaddingValues()
    return PaddingValues(
        start = edges.calculateStartPadding(layoutDirection),
        end = edges.calculateEndPadding(layoutDirection),
        bottom = edges.calculateBottomPadding(),
    )
}
