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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice

/**
 * Visual or Text, one choice for the whole page, pinned under the transport: the draft as the step grid over the chart,
 * or as the ChordPro file it is, typed into. A row of its own at the start, since the transport's row has no width left
 * at 360 dp; one segmented row is as tall as the tabs a screen pins, within the budget the keyboard leaves.
 */
@Composable
internal fun BackingViewToggle(
    modifier: Modifier = Modifier,
    isTextShown: Boolean,
    onTextShownChanged: (Boolean) -> Unit,
    contentPadding: PaddingValues,
) = SegmentedChoice(
    modifier = modifier
        .padding(start = contentPadding.calculateStartPadding(LocalLayoutDirection.current) + 16.dp, top = 8.dp, bottom = 4.dp)
        // A choice fills what it is given, so it is given a segment's room per option.
        .width(VIEW_SEGMENT_WIDTH * 2),
    options = listOf(
        false to stringResource(Res.string.backing_view_visual),
        true to stringResource(Res.string.backing_view_text),
    ),
    selected = isTextShown,
    shouldApplyPadding = false,
    isInline = true,
    onSelected = { picked -> if (picked != isTextShown) onTextShownChanged(picked) },
)

/** The width of one of the choice's segments, enough for "Visual" and "Text" in every language at the default text size. */
private val VIEW_SEGMENT_WIDTH = 112.dp
