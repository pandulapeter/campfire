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
import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.presentation.ui.components.LOADING_INDICATOR_DELAY
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.print.PrintLabels
import com.pandulapeter.campfire.presentation.ui.print.PrintSource
import com.pandulapeter.campfire.presentation.ui.tabs.TabNoticeLabels
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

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
        val sources = holders.exportController.printSources
        state.readSource(
            read = { sources.read(dialog) },
            analysed = { source, player -> sources.analysed(source, dialog, tabNoticeLabels, labels.sections, player) },
        )
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        state.failed = true
    }
}

/**
 * Shows what [read] answers and waits with [analysed], which takes seconds for a whole library, until the PDF, which alone
 * needs it, is the format picked. Read with the PDF on already, the source is shown without it only once it is found to
 * take a moment, as the options for what the songs hold would otherwise fold out right after the rest. Another player picked
 * for the PDF has it analysed again, the source shown staying the last player's meanwhile, so that no option folds away and
 * back.
 */
internal suspend fun ExportState.readSource(
    read: suspend () -> PrintSource,
    analysed: suspend (PrintSource, PrintPlayer) -> PrintSource,
) = coroutineScope {
    val unanalysed = read()
    val showing = launch {
        if (settings.format == PrintSettings.Format.PDF) delay(LOADING_INDICATOR_DELAY)
        source = unanalysed
    }
    snapshotFlow { player.takeIf { settings.format == PrintSettings.Format.PDF } }.filterNotNull().distinctUntilChanged().collectLatest { picked ->
        if (picked != PrintPlayer()) println("Share screen: PDF for $picked")
        val printed = analysed(unanalysed, picked)
        showing.cancel()
        source = printed
        analysedPlayer = picked
    }
}
