/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.songFilters

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.pandulapeter.campfire.data.model.song.Tag
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_cloud_off
import com.pandulapeter.campfire.presentation.resources.ic_label
import com.pandulapeter.campfire.presentation.resources.ic_sync
import com.pandulapeter.campfire.presentation.resources.songs_tags_followed
import com.pandulapeter.campfire.presentation.resources.songs_tags_no_longer_updated
import com.pandulapeter.campfire.presentation.resources.songs_tags_none
import com.pandulapeter.campfire.presentation.ui.components.labels.tagColor
import org.jetbrains.compose.resources.painterResource

/**
 * One tag as the song filters and the song picker offer it. [Tag.NONE] goes without the icon every real tag carries, and
 * the marks of the followed songs have icons of their own, which is what tells each from a tag somebody gave that name.
 */
@Composable
fun TagFilterChip(
    tag: Tag,
    isSelected: Boolean,
    onClick: () -> Unit,
) = CountedFilterChip(
    label = tagLabel(tag),
    songCount = tag.songCount,
    isSelected = isSelected,
    onClick = onClick,
    leadingIcon = when (tag.name) {
        Tag.NONE -> null
        Tag.FOLLOWED -> painterResource(Res.drawable.ic_sync)
        Tag.NO_LONGER_UPDATED -> painterResource(Res.drawable.ic_cloud_off)
        else -> painterResource(Res.drawable.ic_label)
    },
    leadingIconFill = if (tag.isNone || tag.isMark) Color.Unspecified else tagColor(tag.name)?.color() ?: Color.Unspecified,
    maxLabelWidth = if (tag.isNone || tag.isMark) Dp.Unspecified else MAX_TAG_WIDTH,
)

/** What [tag] reads as: a tag its own name, and the values no song writes theirs in the app's language. */
@Composable
internal fun tagLabel(tag: Tag) = when (tag.name) {
    Tag.NONE -> stringResource(Res.string.songs_tags_none)
    Tag.FOLLOWED -> stringResource(Res.string.songs_tags_followed)
    Tag.NO_LONGER_UPDATED -> stringResource(Res.string.songs_tags_no_longer_updated)
    else -> tag.name
}
