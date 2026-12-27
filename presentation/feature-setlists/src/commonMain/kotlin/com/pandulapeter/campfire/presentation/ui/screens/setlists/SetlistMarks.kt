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

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.data.model.follow.FollowedMark
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_archive
import com.pandulapeter.campfire.presentation.resources.ic_people
import com.pandulapeter.campfire.presentation.resources.setlists_archived
import com.pandulapeter.campfire.presentation.resources.shared_link_mark
import com.pandulapeter.campfire.presentation.ui.components.labels.icon
import com.pandulapeter.campfire.presentation.ui.components.labels.label
import com.pandulapeter.campfire.presentation.ui.components.NameMark
import org.jetbrains.compose.resources.painterResource

/**
 * The marks before a setlist's name, in its header and in the header's pushed copy. A setlist is only ever on the screen
 * archived because the filter was asked to show them, so that mark is what tells it from the ones still in use.
 */
@Composable
internal fun SetlistMarks(
    isArchived: Boolean,
    isShared: Boolean,
    followedMark: FollowedMark?,
) {
    NameMark(
        icon = if (isArchived) painterResource(Res.drawable.ic_archive) else null,
        description = stringResource(Res.string.setlists_archived),
    )
    NameMark(
        icon = if (isShared) painterResource(Res.drawable.ic_people) else null,
        description = stringResource(Res.string.shared_link_mark),
    )
    NameMark(
        icon = followedMark?.let { painterResource(it.icon) },
        description = stringResource((followedMark ?: FollowedMark.FOLLOWED).label),
    )
}
