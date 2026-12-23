/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.audience_preview_show
import com.pandulapeter.campfire.presentation.resources.audience_screen
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.ControlPillFrame
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.DockControlPill
import kotlinx.coroutines.flow.collectLatest

/**
 * The [preview] as a row over the song's page: every part of the song by its name and its first words, the one the
 * audience sees filled and brought into view as the song moves on.
 */
@Composable
internal fun AudiencePreviewStrip(modifier: Modifier = Modifier, preview: AudiencePreview, contentPadding: PaddingValues) = AnimatedVisibility(
    modifier = modifier,
    visibleState = preview.visibility,
    enter = fadeIn() + expandVertically(),
    exit = fadeOut() + shrinkVertically(),
) {
    val listState = rememberLazyListState()
    val shownPart = preview.shownPart
    LaunchedEffect(preview, listState) {
        snapshotFlow { preview.parts to preview.shownPart }.collectLatest { (parts, part) ->
            // Whoever is looking through the parts is not taken away from them. The one before it stays in view, so that
            // there is always a way back.
            if (part != null && part in parts.indices && !listState.isScrollInProgress) listState.animateScrollToItem((part - 1).coerceAtLeast(0))
        }
    }
    val layoutDirection = LocalLayoutDirection.current
    val label = stringResource(Res.string.audience_screen)
    val pickLabel = stringResource(Res.string.audience_preview_show)
    LazyRow(
        modifier = Modifier.fillMaxWidth().height(STRIP_HEIGHT).selectableGroup().semantics { contentDescription = label },
        state = listState,
        contentPadding = PaddingValues(
            start = contentPadding.calculateStartPadding(layoutDirection) + EDGE_PADDING,
            end = contentPadding.calculateEndPadding(layoutDirection) + EDGE_PADDING,
        ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        itemsIndexed(preview.parts) { index, part ->
            PartPill(part = part, isShown = index == shownPart, onClickLabel = pickLabel, onClick = { preview.pick(part) })
        }
    }
}

@Composable
private fun PartPill(part: AudiencePreview.Part, isShown: Boolean, onClickLabel: String, onClick: () -> Unit) = DockControlPill(
    modifier = Modifier.height(PILL_HEIGHT),
    shape = RoundedCornerShape(12.dp),
    frame = if (isShown) ControlPillFrame.TONAL else ControlPillFrame.OUTLINED,
    onClickLabel = onClickLabel,
    onClick = onClick,
) {
    Column(
        modifier = Modifier.fillMaxHeight().widthIn(max = MAXIMUM_PILL_WIDTH).padding(horizontal = 12.dp).semantics { selected = isShown },
        verticalArrangement = Arrangement.Center,
    ) {
        if (part.heading != null) Text(text = part.heading, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            text = part.words,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val STRIP_HEIGHT = 48.dp
private val PILL_HEIGHT = 40.dp
private val MAXIMUM_PILL_WIDTH = 176.dp
private val EDGE_PADDING = 16.dp
