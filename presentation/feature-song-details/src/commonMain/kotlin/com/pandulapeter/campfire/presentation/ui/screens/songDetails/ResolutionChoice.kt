/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.pandulapeter.campfire.data.model.importing.ImportConflictResolution
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.import_conflicts_keep_both
import com.pandulapeter.campfire.presentation.resources.import_conflicts_replace
import com.pandulapeter.campfire.presentation.ui.components.controls.segmentShape
import com.pandulapeter.campfire.presentation.ui.components.shrinkToFit

/**
 * Keep both and Replace side by side, so that which one the review's Import does is plain without opening anything. The
 * chosen one is filled with the primary colour, since the segmented buttons' own fill is the card's colour.
 */
@Composable
internal fun ResolutionChoice(
    modifier: Modifier = Modifier,
    resolution: ImportConflictResolution,
    onResolutionSelected: (ImportConflictResolution) -> Unit,
) = SingleChoiceSegmentedButtonRow(modifier = modifier) {
    val options = listOf(
        ImportConflictResolution.KEEP_BOTH to stringResource(Res.string.import_conflicts_keep_both),
        ImportConflictResolution.REPLACE to stringResource(Res.string.import_conflicts_replace),
    )
    options.forEachIndexed { index, (value, label) ->
        SegmentedButton(
            selected = value == resolution,
            onClick = { onResolutionSelected(value) },
            shape = segmentShape(index = index, count = options.size),
            colors = SegmentedButtonDefaults.colors(
                activeContainerColor = MaterialTheme.colorScheme.primary,
                activeContentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            // The fill marks the choice, and the check mark would take the room a label needs on a phone.
            icon = {},
            label = {
                Text(
                    // The row is as wide as its segments' least widths, which a label gives as its longest word's.
                    modifier = Modifier.width(IntrinsicSize.Max),
                    text = label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = LocalTextStyle.current.fontSize.shrinkToFit(),
                )
            },
        )
    }
}
