/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.pandulapeter.campfire.presentation.ui.platform.rememberClipboardTextReader
import com.pandulapeter.campfire.presentation.ui.widget.WidgetFiles
import kotlinx.coroutines.flow.Flow

/**
 * Opens the app's own `campfire://` links the system hands the shell ([openAppLink]), a launcher shortcut's among them:
 * never a shared link or the sign-in redirect, which the shells take first. Android, iOS, and the desktop, whose packages
 * register the scheme; the web opens the same places by their addresses. A widget not drawn again since its setlist was
 * renamed still links to the old name, so the renames [widgetFiles]' snapshot knows are followed.
 */
@Composable
internal fun AppLinksEffect(viewModel: CampfireViewModel, appLinks: Flow<String>, widgetFiles: WidgetFiles? = null) {
    val clipboard = rememberClipboardTextReader()
    LaunchedEffect(viewModel, appLinks, clipboard, widgetFiles) {
        val renamedSetlists: suspend () -> Map<String, String> = { widgetFiles?.readSnapshot()?.renamedSetlists.orEmpty() }
        appLinks.collect { viewModel.openAppLink(link = it, clipboard = clipboard, renamedSetlists = renamedSetlists) }
    }
}
