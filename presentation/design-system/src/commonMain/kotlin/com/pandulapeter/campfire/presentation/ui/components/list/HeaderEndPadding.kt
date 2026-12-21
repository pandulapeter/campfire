/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.list

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp

/**
 * The room after a section header's content: the header row reaches through the grid's end padding to the edge the app
 * bar's reach is measured from, while cards stop before the scroller's touch column. Both follow the column's spring, so
 * they are read while laid out.
 */
@Composable
fun rememberHeaderEndPadding(scrollerColumn: FastScrollerColumn, contentPadding: PaddingValues): () -> Dp {
    val layoutDirection = LocalLayoutDirection.current
    return remember(scrollerColumn, contentPadding, layoutDirection) {
        { scrollerColumn.width() + contentPadding.calculateEndPadding(layoutDirection) }
    }
}
