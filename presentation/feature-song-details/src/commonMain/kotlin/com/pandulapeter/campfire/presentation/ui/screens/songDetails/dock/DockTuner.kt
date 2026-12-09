/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import androidx.compose.runtime.Immutable

/**
 * The tuner as the dock's instrument card holds it: [onClick] opens its sheet, and [isOpen] says whether the sheet is
 * open, which its button shows as the click's shows the click sounding. A function rather than a value, read only by the
 * button, so that the sheet opening recomposes the button rather than the dock it is threaded through.
 */
@Immutable
internal class DockTuner(
    val onClick: () -> Unit,
    val isOpen: () -> Boolean,
)
