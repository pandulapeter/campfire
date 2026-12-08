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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.ic_attachment_document
import com.pandulapeter.campfire.presentation.resources.ic_backing
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.controls.segmentShape
import org.jetbrains.compose.resources.painterResource

/**
 * Visual or Text, one choice for the whole page, at the start of the transport's row ([BackingControls]): the draft as
 * the step grid over the chart, or as the ChordPro file it is, typed into. Its segments are icons, the step grid's and a
 * page of text, each named by its tooltip: at 360 dp the pill and play leave the row 116 dp, too little for "Visual" in
 * most of the app's languages ("Візуально", "Wizualnie", "Vizuálně"), and a label cut short would leave the choice
 * unreadable.
 */
@Composable
internal fun BackingViewToggle(
    modifier: Modifier = Modifier,
    isTextShown: Boolean,
    onTextShownChanged: (Boolean) -> Unit,
) = SingleChoiceSegmentedButtonRow(modifier = modifier.width(VIEW_SEGMENT_WIDTH * 2)) {
    val options = listOf(
        Triple(false, stringResource(Res.string.backing_view_visual), Res.drawable.ic_backing),
        Triple(true, stringResource(Res.string.backing_view_text), Res.drawable.ic_attachment_document),
    )
    options.forEachIndexed { index, (value, label, icon) ->
        // The wrapper takes the segment's share of the row: Material's own weight on the button no longer reaches it.
        CampfireTooltip(modifier = Modifier.weight(1f), label = label) {
            SegmentedButton(
                modifier = Modifier.fillMaxWidth(),
                selected = value == isTextShown,
                onClick = { if (value != isTextShown) onTextShownChanged(value) },
                shape = segmentShape(index = index, count = options.size),
                icon = {},
                contentPadding = PaddingValues(0.dp),
                label = { Icon(painter = painterResource(icon), contentDescription = label) },
            )
        }
    }
}

/**
 * The width of one of the choice's segments: at 360 dp the row's start margin, the pill, the gap, play, and the end inset
 * (16 + 156 + 8 + 48 + 8 dp) leave 124 dp, less the 8 dp before the pill.
 */
private val VIEW_SEGMENT_WIDTH = 56.dp
