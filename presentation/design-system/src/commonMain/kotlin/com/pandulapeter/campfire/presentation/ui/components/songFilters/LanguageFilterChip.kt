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
import androidx.compose.ui.unit.Dp
import com.pandulapeter.campfire.data.model.song.SongLanguage
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_language
import com.pandulapeter.campfire.presentation.ui.components.labels.languageLabel
import org.jetbrains.compose.resources.painterResource

/**
 * One language as the song filters and the song picker offer it. [SongLanguage.UNKNOWN] goes without the mark every real
 * language carries, as [TagFilterChip] leaves it off the songs without a tag.
 */
@Composable
fun LanguageFilterChip(
    language: SongLanguage,
    isSelected: Boolean,
    onClick: () -> Unit,
) = CountedFilterChip(
    label = languageLabel(language.code),
    songCount = language.songCount,
    isSelected = isSelected,
    onClick = onClick,
    leadingIcon = if (language.isNone) null else painterResource(Res.drawable.ic_language),
    maxLabelWidth = if (language.isNone) Dp.Unspecified else MAX_TAG_WIDTH,
)
