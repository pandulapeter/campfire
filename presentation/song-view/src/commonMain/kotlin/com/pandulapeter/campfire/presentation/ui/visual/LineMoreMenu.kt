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

import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_bar_more
import com.pandulapeter.campfire.presentation.resources.ic_more
import com.pandulapeter.campfire.presentation.resources.visual_delete_line
import com.pandulapeter.campfire.presentation.resources.visual_new_section_here
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.components.menu.rememberOverflowMenuState
import org.jetbrains.compose.resources.painterResource

/**
 * More, the last of a line's actions on the Visual pane ([TypedLineActions]): a dropdown of what is wanted less often than
 * the row's own, New section from here (where the line can start one, [onSectionSplit]: the popup of kinds,
 * [LyricSectionKindMenu], opened from the same button as its entry is picked) and Delete line ([onDeleted]). Neither the
 * menu nor its entries take the focus, which would end the line's typing.
 */
@Composable
internal fun LineMoreMenu(
    modifier: Modifier,
    onSectionSplit: ((environment: String, label: String?) -> Unit)?,
    onDeleted: () -> Unit,
) {
    val kinds = rememberOverflowMenuState()
    val menu = @Composable {
        val item = Modifier.focusProperties { canFocus = false }
        OverflowMenu(
            isFocusable = false,
            button = { open ->
                CampfireIconButton(
                    modifier = modifier,
                    icon = painterResource(Res.drawable.ic_more),
                    label = stringResource(Res.string.backing_bar_more),
                    onClick = open,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(),
                )
            },
        ) { select ->
            if (onSectionSplit != null) {
                CampfireMenuItem(modifier = item, text = { Text(stringResource(Res.string.visual_new_section_here)) }, onClick = { select(kinds::open) })
            }
            CampfireMenuItem(modifier = item, text = { Text(stringResource(Res.string.visual_delete_line)) }, onClick = { select(onDeleted) })
        }
    }
    if (onSectionSplit == null) {
        menu()
    } else {
        LyricSectionKindMenu(state = kinds, button = { menu() }, onPicked = onSectionSplit, onChorusRepeated = null, isFocusable = false)
    }
}
