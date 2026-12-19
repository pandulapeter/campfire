/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.setlists

import androidx.compose.foundation.interaction.MutableInteractionSource
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenuState

/**
 * What a setlist's header shares with the summary under it, which are items of the list of their own: the [press] that
 * lights both up, and the header's [menu], which a right click on either opens.
 */
internal class SetlistHeadingShared {
    val press = MutableInteractionSource()
    val menu = OverflowMenuState()
}
