/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.share

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.followed_needs_newer_campfire
import com.pandulapeter.campfire.presentation.resources.songs_tags_no_longer_updated
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** How a followed link is doing: that it brings no more changes, or needs a newer Campfire to, or when it last brought one. */
@Composable
fun followedStatusText(link: FollowedLink): String = when {
    link.isNoLongerUpdated -> stringResource(Res.string.songs_tags_no_longer_updated)
    link.needsNewerCampfire -> stringResource(Res.string.followed_needs_newer_campfire)
    else -> updatedOnText(Instant.fromEpochMilliseconds(link.updatedAtEpochMillis).toLocalDateTime(TimeZone.currentSystemDefault()).date)
}
