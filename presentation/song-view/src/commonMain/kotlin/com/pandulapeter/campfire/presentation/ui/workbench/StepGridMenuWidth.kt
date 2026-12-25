/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * How wide a dropdown of the step grid is whose words need [width] at the ordinary text size: wider with the text, or
 * "Downstroke" would be broken between two letters, up to the widest Material makes a menu.
 */
@Composable
internal fun menuWidthOf(width: Dp): Dp = with(LocalDensity.current) { width.value.sp.toDp() }.coerceIn(width, maxOf(width, MENU_MAX_WIDTH))

private val MENU_MAX_WIDTH = 280.dp
