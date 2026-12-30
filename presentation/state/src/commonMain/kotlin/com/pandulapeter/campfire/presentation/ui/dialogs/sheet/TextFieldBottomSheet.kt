/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.sheet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.dialogs.SingleConfirmation

/**
 * A form in the app's usual sheet, with its actions in the header and its original fields kept in one composition.
 * The header's close button cancels the draft. Content keeps clear of the keyboard and system bars, while the sheet
 * handles short windows the same way as the assignment sheets.
 *
 * @param text Handed the sheet's `contentPadding`, which scrolling content applies inside its scroll, so that it scrolls on
 *   under the navigation bar, and anything else leaves under its last row. A keyboard action that finishes the form
 *   closes the sheet through its scope's `close`, as the confirm button does.
 * @param confirmButton Handed the sheet's `close`, which a confirmation calls once it has written the draft, so that the
 *   sheet slides away rather than being gone in one frame.
 * @param startButton Before the confirm button in the header, handed the sheet's `close` too, for an action that ends the
 *   form another way (a Remove).
 * @param retainHeight Keeps a list editor at its largest measured height while it is open, so filtering or removing
 *   rows does not move the header and search field. The navigation bar's padding is not retained, and the keyboard
 *   pads the sheet outside it, so the sheet returns to its content's height when the keyboard closes. Small lists still
 *   open at their content's height.
 * @param confirmation See [CampfireBottomSheet].
 */
@Composable
fun TextFieldBottomSheet(
    onDismissRequest: () -> Unit,
    title: String,
    subtitle: String = "",
    retainHeight: Boolean = false,
    confirmation: SingleConfirmation? = null,
    text: @Composable BottomSheetContentScope.(contentPadding: PaddingValues) -> Unit,
    confirmButton: @Composable (close: () -> Unit) -> Unit,
    startButton: (@Composable (close: () -> Unit) -> Unit)? = null,
) = CampfireBottomSheet(
    title = title,
    subtitle = subtitle,
    actions = { close ->
        startButton?.invoke(close)
        confirmButton(close)
    },
    confirmation = confirmation,
    onDismiss = onDismissRequest,
) { contentPadding ->
    Box(
        modifier = Modifier
            .weight(1f, fill = false)
            .then(
                if (retainHeight) {
                    Modifier.retainSheetContentHeight(contentPadding)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 24.dp)
            .padding(top = 8.dp),
    ) {
        ProvideTextStyle(MaterialTheme.typography.bodyMedium) { this@CampfireBottomSheet.text(contentPadding) }
    }
}
