/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import com.pandulapeter.campfire.presentation.ui.components.WholeWordText
import com.pandulapeter.campfire.presentation.ui.songView.model.FoldToggle
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.songLayout.UNNAMED_SECTION_HEADER

/**
 * A section's name, followed by the chevron that folds it where it can be folded; only the chevron for a section with
 * no name ([UNNAMED_SECTION_HEADER]), or the room for it where it cannot. [chevronDescription] names the chevron instead
 * of the default "Hide the section"; the row it stands in is what is pressed ([FoldGestures]). [afterHeader] stands
 * right after the name (a grid's backing controls), the chevron still at the far end where it is there.
 */
@Composable
internal fun SectionTitle(
    modifier: Modifier = Modifier,
    header: String,
    toggle: FoldToggle?,
    style: TextStyle,
    chevronSize: Dp,
    isChevronAtEnd: Boolean = false,
    chevronDescription: String? = null,
    afterHeader: @Composable () -> Unit = {},
) = Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
) {
    // The name and what follows it take the row up to the chevron at its end, or only their own width where the chevron
    // follows them; either way the name wraps before it pushes what follows it out (weighted, it is measured last).
    Row(
        modifier = Modifier.weight(1f, fill = isChevronAtEnd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // An empty name is still laid out, so that a pill with only the chevron in it is as tall as the named ones.
        WholeWordText(
            modifier = Modifier
                .weight(1f, fill = false)
                .then(if (header != UNNAMED_SECTION_HEADER) Modifier.semantics { heading() } else Modifier),
            text = header,
            style = style,
            color = MaterialTheme.colorScheme.primary,
        )
        afterHeader()
    }
    // The chevron's place is kept in an unnamed pill that has none, which would otherwise be a sliver.
    if (toggle == null && header == UNNAMED_SECTION_HEADER) Spacer(modifier = Modifier.size(chevronSize))
    toggle?.let {
        val change = LocalSongChange.current
        FoldChevron(
            modifier = Modifier
                .padding(start = if (header == UNNAMED_SECTION_HEADER) 0.dp else FOLD_CHEVRON_GAP)
                .size(chevronSize)
                // Read only mode takes the chevrons away and brings them back as a staged change of the song (SongChange).
                .graphicsLayer { alpha = foldChevronAlpha(change) },
            kind = null,
            isExpanded = it.isExpanded,
            tint = MaterialTheme.colorScheme.primary,
            description = chevronDescription,
        )
    }
}
