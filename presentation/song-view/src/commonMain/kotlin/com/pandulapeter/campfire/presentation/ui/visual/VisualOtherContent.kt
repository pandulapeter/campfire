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

import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.visual_edit_source
import com.pandulapeter.campfire.presentation.ui.chart.PART_HEAD_MAX_WIDTH
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.presentation.ui.songView.GridBackingControls
import com.pandulapeter.campfire.presentation.ui.songView.LocalOpensSongImages
import com.pandulapeter.campfire.presentation.ui.songView.TabSilenceChip

/**
 * One quiet row standing where the song holds something the Visual pane does not draw as words (a tab, sheet music, a
 * picture, a grid among the words, a recall): its [icon] where the app has one for it and its [name], or its lines as
 * written in the name's place ([written], [WrittenLines]). A press on it ([onType]) types it as written: [source], the
 * field over its lines ([VisualSourceField]), then stands in the row's place. The row is as wide as a part's head at
 * most, so that its chips stay by its name in a wide window. A tab, a tune, or a picture is drawn under it, as wide as
 * the row ([VisualDrawnContent], from [drawn], its lines as [LocalVisualContentDrawing] reads them), and under the field
 * too, following the typing once it rests. A press on the picture is one on its row, its sheet opening it over the window. A tab's or a tune's row has the backing chips of its [backingPlace] after its
 * name, as a grid's head has: on this pane the style chip alone ([GridBackingControls]), which opens the song's styles
 * for it, and the one saying why a tab is silent ([TabSilenceChip]). Where the part's head names it and stands for its chips ([isNamedByHead]), there is no row but its lines as
 * written.
 */
@Composable
internal fun VisualOtherContent(
    modifier: Modifier = Modifier,
    icon: Painter?,
    name: String,
    drawn: String? = null,
    written: List<String>? = null,
    backingPlace: BackingPlace? = null,
    isNamedByHead: Boolean = false,
    onType: (() -> Unit)? = null,
    source: (@Composable () -> Unit)? = null,
) = Column(
    modifier = modifier.fillMaxWidth().then(
        if (onType == null || source != null) {
            Modifier
        } else {
            Modifier.typedLineBackdrop(isTypedInto = false).clickable(onClickLabel = stringResource(Res.string.visual_edit_source), onClick = onType)
        },
    ),
) {
    when {
        source != null -> source()
        !isNamedByHead -> OtherContentRow(icon = icon, name = name, written = written, backingPlace = backingPlace)
        written != null -> OtherContentRow(icon = null, name = name, written = written, backingPlace = null)
    }
    val drawing = LocalVisualContentDrawing.current
    val shown = rememberRested(drawn, isTyping = source != null)
    if (shown != null && drawing != null) {
        CompositionLocalProvider(LocalOpensSongImages provides (onType == null)) {
            VisualDrawnContent(drawing = drawing, text = shown, tabs = (backingPlace as? BackingPlace.Tabs)?.environments.orEmpty())
        }
    }
}

/** The row's own line: its icon, its name (or its lines as written), and its backing chips. */
@Composable
private fun OtherContentRow(
    icon: Painter?,
    name: String,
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
        TabSilenceChip(place = backingPlace, style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.weight(1f))
    }
}
