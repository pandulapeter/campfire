/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.bounceHorizontalScroll
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.keyShortcut
import org.jetbrains.compose.resources.painterResource

/**
 * @param groups Rendered in order with a divider between them, which is the only thing that tells them apart.
 * @param label What the row is about where it is not the content row (`caretContextLabel`): drawn first, de-emphasised and
 *   not a button, so that the row changing under the caret says what it changed to.
 */
@Composable
internal fun EditorToolbarRow(
    modifier: Modifier = Modifier,
    groups: List<List<EditorInsertion>>,
    contentPadding: PaddingValues,
    scrollState: ScrollState = rememberScrollState(),
    label: String? = null,
    onInsert: (EditorInsertion) -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .bounceHorizontalScroll(scrollState)
            .padding(
                start = contentPadding.calculateStartPadding(layoutDirection) + TOOLBAR_PADDING,
                end = contentPadding.calculateEndPadding(layoutDirection) + TOOLBAR_PADDING,
            ),
        horizontalArrangement = Arrangement.spacedBy(TOOLBAR_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (label != null) {
            Text(
                text = label,
                modifier = Modifier.padding(end = TOOLBAR_GAP),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        groups.forEachIndexed { index, group ->
            if (index > 0) EditorToolbarDivider()
            group.forEach { insertion ->
                val imagePick = insertion.imagePick
                val action = insertion.action
                val players = insertion.players
                if (imagePick != null) {
                    EditorImageButton(label = insertion.label, imagePick = imagePick)
                } else if (players != null) {
                    EditorPlayersButton(label = insertion.label, textFieldState = players)
                } else if (action != null) {
                    EditorToolbarButton(label = insertion.label, onClick = action)
                } else if (insertion.choices.isEmpty()) {
                    EditorToolbarButton(
                        label = insertion.label,
                        icon = insertion.icon?.let { painterResource(it) },
                        shortcut = insertion.formatting?.keyShortcut,
                        onClick = { onInsert(insertion) },
                    )
                } else {
                    EditorToolbarMenuButton(
                        label = insertion.label,
                        choices = insertion.choices.map { it.label },
                        onChoiceSelected = { index -> onInsert(insertion.choices[index]) },
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorToolbarDivider() = VerticalDivider(modifier = Modifier.height(DIVIDER_HEIGHT).padding(horizontal = TOOLBAR_GAP))

internal val TOOLBAR_PADDING = 16.dp
internal val TOOLBAR_GAP = 4.dp
private val DIVIDER_HEIGHT = 24.dp
