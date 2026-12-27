/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.labels

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.data.model.follow.FollowedMark
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_share
import com.pandulapeter.campfire.presentation.resources.shared_link_mark
import com.pandulapeter.campfire.presentation.ui.components.NameMark
import org.jetbrains.compose.resources.painterResource

/**
 * What stands before the title of a song that others see through a link, on its card and in song details alike: the share mark
 * of one the reader shares ([isShared]), or the mark of one somebody else shares with them ([followedMark]). It grows
 * with the text it stands before.
 */
@Composable
fun SongLinkMarks(
    isShared: Boolean,
    followedMark: FollowedMark?,
) {
    val size = with(LocalDensity.current) { 18.sp.toDp() }
    NameMark(
        icon = if (isShared) painterResource(Res.drawable.ic_share) else null,
        description = stringResource(Res.string.shared_link_mark),
        size = size,
        gap = 6.dp,
    )
    NameMark(
        icon = followedMark?.let { painterResource(it.icon) },
        description = stringResource((followedMark ?: FollowedMark.FOLLOWED).label),
        size = size,
        gap = 6.dp,
    )
}
