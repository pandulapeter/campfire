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
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_new_style
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession

/**
 * New style ([BackingSession.newStyle]) as the menu and the style picker offer it, into [session]'s draft, the style
 * named "New style" in the app's language: a name a built-in or a library style may have too, which Save then asks
 * about as for any other.
 */
@Composable
fun rememberNewStyle(session: BackingSession): () -> Unit {
    val name = stringResource(Res.string.backing_new_style)
    return remember(session, name) { { session.newStyle(name) } }
}
