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
import com.pandulapeter.campfire.presentation.resources.style_own_name
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.freeLibraryStyleName

/**
 * New style ([BackingSession.newStyle]) as the menu and the style picker offer it, into [session]'s draft, the style
 * named "My style" in the app's language, numbered apart from the styles of the library ([BackingStyles.styles]) as it is
 * pressed, so that Save offers a name no library style takes.
 */
@Composable
fun rememberNewStyle(session: BackingSession, styles: BackingStyles): () -> Unit {
    val name = stringResource(Res.string.style_own_name)
    return remember(session, styles, name) { { session.newStyle(freeLibraryStyleName(name, styles.styles.value)) } }
}
