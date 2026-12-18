/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_file_remove
import com.pandulapeter.campfire.presentation.ui.components.RemoveButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.LocalIsSheetClosing

/**
 * The Remove of a groovebox sheet's or panel's header (a track, a bar, a section, a chord, a style): the app's trash
 * [RemoveButton], since these sheets have no Save for it to stand beside and an undoable removal is no action to draw the
 * eye. Pressed once: a sheet stays tappable while it slides out, and Ctrl / Cmd + S, which presses a sheet's Save, never
 * presses it.
 */
@Composable
fun SheetRemoveButton(
    modifier: Modifier = Modifier,
    onRemove: () -> Unit,
    close: () -> Unit,
    iconModifier: Modifier = Modifier,
) {
    val isClosing = LocalIsSheetClosing.current
    RemoveButton(
        modifier = modifier,
        label = stringResource(Res.string.song_file_remove),
        onClick = {
            if (!isClosing()) {
                onRemove()
                close()
            }
        },
        iconModifier = iconModifier,
    )
}
