/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_new_groove
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession

/**
 * New groove ([BackingSession.newGroove]) as the menu and the groove picker offer it, into [session]'s draft, the groove
 * named "New groove" in the app's language: a name a built-in or a library groove may have too, which Save then asks
 * about as for any other.
 */
@Composable
internal fun rememberNewGroove(session: BackingSession): () -> Unit {
    val name = stringResource(Res.string.backing_new_groove)
    return remember(session, name) { { session.newGroove(name) } }
}
