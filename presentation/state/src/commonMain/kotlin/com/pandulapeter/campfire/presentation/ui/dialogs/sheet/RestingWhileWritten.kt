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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.ui.components.ignoresPresses
import com.pandulapeter.campfire.presentation.ui.dialogs.SingleConfirmation

/** What the form in the [CampfireBottomSheet] around it is confirmed with, null for a sheet that waits for no write. */
internal val LocalSheetConfirmation = staticCompositionLocalOf<SingleConfirmation?> { null }

/**
 * The [content] of a [CampfireBottomSheet], taking no press while what [confirmation] let through is being written. The
 * sheet's header stays out of it, with the button and the swipe that close the sheet; its actions rest by themselves
 * ([SheetHeader]).
 */
@Composable
internal fun ColumnScope.RestingWhileWritten(confirmation: SingleConfirmation?, content: @Composable ColumnScope.() -> Unit) {
    if (confirmation == null) return content()
    Column(
        modifier = Modifier.weight(1f, fill = false).ignoresPresses(confirmation::isConfirmed),
        content = content,
    )
}
