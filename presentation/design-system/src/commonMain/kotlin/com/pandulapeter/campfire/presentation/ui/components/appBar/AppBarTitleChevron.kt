/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.appBar

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_expand
import org.jetbrains.compose.resources.painterResource

/**
 * The chevron after an app bar's title saying that the title opens the sheet of what the song is
 * ([appBarTitleTouchTarget]), placed [APP_BAR_TITLE_CHEVRON_GAP] after it.
 */
@Composable
fun AppBarTitleChevron(
    modifier: Modifier = Modifier,
) = Icon(
    modifier = modifier.size(APP_BAR_TITLE_CHEVRON_SIZE),
    painter = painterResource(Res.drawable.ic_expand),
    contentDescription = null,
    tint = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** A little under the titleMedium line it follows; the song details screen's warning in its place is as large. */
val APP_BAR_TITLE_CHEVRON_SIZE = 20.dp

/** The chevron's own artwork leaves the rest of the gap after the title. */
val APP_BAR_TITLE_CHEVRON_GAP = 2.dp
