/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.visual_edit_on_text
import com.pandulapeter.campfire.presentation.ui.chart.PART_HEAD_MAX_WIDTH
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.presentation.ui.songView.GridBackingControls

/**
 * One quiet row standing where the song holds something the Visual pane draws but does not edit (a tab, sheet music, a
 * picture, a grid among the words, a recall): its [icon] where the app has one for it, its [name], and Edit on Text,
 * which takes the editor to that place in the text ([LocalEditOnText], at the written line [line]), so that what a part's
 * Remove or Duplicate takes is seen. The row is as wide as a part's head at most, so that its button stays by its name in
 * a wide window. A tab, a tune, or a picture is drawn under it, as wide as the row ([VisualDrawnContent], from [drawn],
 * its lines as [LocalVisualContentDrawing] reads them); lines it has no drawing for show themselves as written in its
 * name's place ([written], [WrittenLines]). A tab's or a tune's row has
 * the backing chips of its [backingPlace] after its name, as a grid's head has: on this pane the style chip alone
 * ([GridBackingControls]), which opens the song's styles for it.
 */
@Composable
internal fun VisualOtherContent(
    modifier: Modifier = Modifier,
    icon: Painter?,
    name: String,
    line: Int,
    breadcrumb: String,
    drawn: String? = null,
    written: List<String>? = null,
    backingPlace: BackingPlace? = null,
) = Column(modifier = modifier.fillMaxWidth()) {
    OtherContentRow(icon = icon, name = name, line = line, breadcrumb = breadcrumb, written = written, backingPlace = backingPlace)
    val drawing = LocalVisualContentDrawing.current
    if (drawn != null && drawing != null) VisualDrawnContent(drawing = drawing, text = drawn, tab = (backingPlace as? BackingPlace.Tab)?.environment)
}

/** The row's own line: its icon, its name (or its lines as written), and Edit on Text. */
@Composable
private fun OtherContentRow(
    icon: Painter?,
    name: String,
    line: Int,
    breadcrumb: String,
    written: List<String>?,
    backingPlace: BackingPlace?,
) = Row(
    modifier = Modifier.widthIn(max = PART_HEAD_MAX_WIDTH).fillMaxWidth().heightIn(min = 48.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    if (icon != null) Icon(modifier = Modifier.padding(end = 8.dp).size(18.dp), painter = icon, contentDescription = null, tint = color)
    if (written != null) {
        WrittenLines(modifier = Modifier.weight(1f), lines = written)
    } else {
        Text(modifier = Modifier.weight(1f, fill = backingPlace == null), text = name, style = MaterialTheme.typography.bodyMedium, color = color)
    }
    if (backingPlace != null) {
        GridBackingControls(place = backingPlace, style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.weight(1f))
    }
    val editOnText = LocalEditOnText.current
    if (editOnText != null) {
        TextButton(
            onClick = {
                println("Visual edit on Text: $breadcrumb")
                editOnText(line)
            },
        ) { Text(stringResource(Res.string.visual_edit_on_text)) }
    }
}
