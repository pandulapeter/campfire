/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.setlists

import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.library.NewerVersionFiles
import com.pandulapeter.campfire.presentation.localization.grouped
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_update
import com.pandulapeter.campfire.presentation.resources.setlists_newer_version
import com.pandulapeter.campfire.presentation.resources.setlists_newer_version_hint
import com.pandulapeter.campfire.presentation.ui.components.CampfireListItem
import com.pandulapeter.campfire.presentation.ui.components.list.ListTopFade
import com.pandulapeter.campfire.presentation.ui.components.list.fadingUnderListTop
import com.pandulapeter.campfire.presentation.ui.components.list.listItemAnimation
import com.pandulapeter.campfire.presentation.ui.platform.appBuild
import com.pandulapeter.campfire.presentation.ui.platform.updatePageUrl
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.painterResource

/** [newerVersionItem] of what [filesFlow] names, read as the list is laid out. */
@Composable
internal fun rememberNewerVersionItem(
    filesFlow: StateFlow<NewerVersionFiles>,
    openUrl: (String) -> Unit,
): LazyGridScope.(LazyGridState, hasLoadedLibrary: Boolean, ListTopFade) -> Unit {
    val files = filesFlow.collectAsStateWithLifecycle()
    return remember(files, openUrl) { { listState, hasLoadedLibrary, topFade -> newerVersionItem(files.value, openUrl, listState, hasLoadedLibrary, topFade) } }
}

/**
 * The setlists of the library only a later version of the app can read ([files]), at the end of the list, since nothing else on the
 * screen says that they are there. Selecting it opens the way to that version, but on the web, which updates itself.
 */
private fun LazyGridScope.newerVersionItem(
    files: NewerVersionFiles,
    openUrl: (String) -> Unit,
    listState: LazyGridState,
    hasLoadedLibrary: Boolean,
    topFade: ListTopFade,
) {
    val count = files.unreadableSetlists.size
    // Nothing of no height is left in the grid, where what measures a fold counts every item as a row.
    if (count > 0) item(
        key = "newer_version",
        span = { GridItemSpan(maxLineSpan) },
        contentType = "newer_version",
    ) {
        val url = remember { updatePageUrl(appBuild) }
        CampfireListItem(
            modifier = listItemAnimation(listState, hasLoadedLibrary).fadingUnderListTop(topFade),
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            leadingContent = { Icon(painter = painterResource(Res.drawable.ic_update), contentDescription = null) },
            headlineContent = { Text(pluralTextResource(Res.plurals.setlists_newer_version, count, count.grouped())) },
            supportingContent = { Text(stringResource(Res.string.setlists_newer_version_hint)) },
            onClick = url?.let { { openUrl(it) } },
        )
    }
}
