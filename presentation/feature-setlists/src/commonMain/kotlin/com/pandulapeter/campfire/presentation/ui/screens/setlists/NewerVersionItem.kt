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

import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.library.NewerVersionFiles
import com.pandulapeter.campfire.presentation.localization.grouped
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_update
import com.pandulapeter.campfire.presentation.resources.setlists_newer_version
import com.pandulapeter.campfire.presentation.resources.setlists_newer_version_hint
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.components.AnimatedVisibilityOnChange
import com.pandulapeter.campfire.presentation.ui.components.list.ListTopFade
import com.pandulapeter.campfire.presentation.ui.components.list.fadingUnderListTop
import com.pandulapeter.campfire.presentation.ui.components.list.listItemAnimation
import com.pandulapeter.campfire.presentation.ui.platform.appBuild
import com.pandulapeter.campfire.presentation.ui.platform.updatePageUrl
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.painterResource

/**
 * The setlists of the library only a later version of the app can read, at the end of the list, since nothing else on the screen
 * says that they are there. Selecting it opens the way to that version; the web build, which updates itself, has none to open.
 */
internal fun LazyGridScope.newerVersionItem(
    newerVersionFilesFlow: StateFlow<NewerVersionFiles>,
    openUrl: (String) -> Unit,
    listState: LazyGridState,
    hasLoadedLibrary: Boolean,
    topFade: ListTopFade,
) = item(
    key = "newer_version",
    span = { GridItemSpan(maxLineSpan) },
    contentType = "newer_version",
) {
    val files by newerVersionFilesFlow.collectAsStateWithLifecycle()
    val count = files.unreadableSetlists.size
    Box(modifier = listItemAnimation(listState, hasLoadedLibrary).fadingUnderListTop(topFade)) {
        AnimatedVisibilityOnChange(visible = count > 0, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            ActionListItem(
                title = pluralTextResource(Res.plurals.setlists_newer_version, count, count.grouped()),
                description = stringResource(Res.string.setlists_newer_version_hint),
                icon = painterResource(Res.drawable.ic_update),
                onClick = { updatePageUrl(appBuild)?.let(openUrl) },
            )
        }
    }
}
