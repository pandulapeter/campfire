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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.grouped
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.visual_written_more
import com.pandulapeter.campfire.presentation.ui.theme.LocalMonospaceFontFamily

/**
 * Lines the Visual pane has no drawing for, shown as they are written (`# arranged by…`, `{new_page}`, `{define: …}`, a
 * LilyPond block), so that a player sees what they are without knowing ChordPro: the first [MAX_SHOWN] in the editor's
 * monospaced font, faded, each on one line, then how many more there are.
 */
@Composable
internal fun WrittenLines(
    modifier: Modifier = Modifier,
    lines: List<String>,
) = Column(modifier = modifier.padding(vertical = 4.dp)) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    // Written lines are code whatever the app's language: read from the left and starting at one edge, so that a brace stays
    // the one typed and the columns of a tab stay over each other.
    val style = MaterialTheme.typography.bodyMedium.copy(
        fontFamily = LocalMonospaceFontFamily.current,
        textDirection = TextDirection.Ltr,
        textAlign = TextAlign.Left,
    )
    lines.take(MAX_SHOWN).forEach { line ->
        Text(modifier = Modifier.fillMaxWidth(), text = line.trimEnd(), style = style, color = color, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
    val more = lines.size - MAX_SHOWN
    if (more > 0) Text(text = pluralTextResource(Res.plurals.visual_written_more, more, more.grouped()), style = MaterialTheme.typography.bodySmall, color = color)
}

private const val MAX_SHOWN = 3
