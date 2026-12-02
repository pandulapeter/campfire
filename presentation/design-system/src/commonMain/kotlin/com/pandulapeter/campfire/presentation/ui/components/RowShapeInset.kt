/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.ui.unit.dp

/**
 * How far a row's rounded hover and press feedback stays from the list's edges on either side. The row takes it off its
 * own padding, so its content stays where it was; a rounded shape reaching the edges would look cut off.
 */
internal val ROW_SHAPE_INSET = 8.dp
