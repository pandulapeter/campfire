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

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind
import com.pandulapeter.campfire.presentation.ui.songView.model.FoldToggle

/**
 * What folds a run of tablature or a grid that shares its section with other lines, or sits in a section without a
 * header, and what is left of the run once it is folded, pressed as [FoldGestures] says. It is named like a section
 * that is nothing but that run would be, and hangs into the section's padding the way a header pill does, so that its
 * text starts on the keyline of the lyrics around it. With no [toggle] (read only mode) it is the run's name alone, which
 * heads a grid its backing's controls stand beside ([GridBackingControls]), as tall as with the chevron. Where the run
 * plays a backing ([backingPlace]), the row shows how far it has played, as a header pill does ([sectionProgress]).
 */
@Composable
internal fun FoldToggleRow(
    modifier: Modifier = Modifier,
    kind: FoldableKind,
    label: String,
    toggle: FoldToggle?,
    style: TextStyle,
    chevronSize: Dp,
    backingPlace: BackingPlace? = null,
) = FoldGestures(toggle = toggle) { gestures ->
    Row(
        modifier = modifier
            .offset(x = -FOLD_TOGGLE_HORIZONTAL_PADDING)
            .clip(MaterialTheme.shapes.small)
            .then(gestures)
            // After the press, so that its ripple is drawn over the progress rather than under it.
            .sectionProgress(backingPlace)
            .padding(horizontal = FOLD_TOGGLE_HORIZONTAL_PADDING, vertical = FOLD_TOGGLE_VERTICAL_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Weighted, so measured after the chevron: a long label wraps rather than squeezing it.
        Text(
            modifier = Modifier.weight(1f, fill = false),
            text = label,
            style = style,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (toggle != null) {
            FoldChevron(
                modifier = Modifier.padding(start = FOLD_CHEVRON_GAP).size(chevronSize),
                kind = kind,
                isExpanded = toggle.isExpanded,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Spacer(modifier = Modifier.height(chevronSize))
        }
    }
}

/** Inside a fold row around its label, which is also how far the row reaches out of its column to the start. */
internal val FOLD_TOGGLE_HORIZONTAL_PADDING = 8.dp
private val FOLD_TOGGLE_VERTICAL_PADDING = 4.dp
