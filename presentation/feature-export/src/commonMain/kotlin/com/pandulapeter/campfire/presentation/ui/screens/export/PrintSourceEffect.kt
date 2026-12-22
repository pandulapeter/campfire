/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.print.PrintLabels
import com.pandulapeter.campfire.presentation.ui.tabs.TabNoticeLabels
import kotlinx.coroutines.CancellationException

/**
 * Reads what [dialog] exports into [state], again on every Retry, and as the song comes to be played another way while the
 * screen is open: its file written by Move to song file, and written back by its Undo.
 */
@Composable
internal fun PrintSourceEffect(
    state: ExportState,
    holders: ExportHolders,
    dialog: DialogType.Export,
    tabNoticeLabels: TabNoticeLabels,
    labels: PrintLabels,
) = LaunchedEffect(dialog, state.attempt, rememberExportedPlayback(holders, dialog)) {
    state.failed = false
    try {
        state.source = holders.exportController.preparePrintSource(dialog, tabNoticeLabels, labels.sections)
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        state.failed = true
    }
}
