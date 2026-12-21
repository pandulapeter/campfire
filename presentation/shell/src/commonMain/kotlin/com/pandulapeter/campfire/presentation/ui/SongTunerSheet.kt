/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.instrument.TunerSheet

/** The tuner sheet over a song, covered while the instrument's or the tuning's choices it opened are put over it. */
@Composable
internal fun SongTunerSheet(viewModel: CampfireViewModel, onDismiss: () -> Unit) {
    val visibleDialog by viewModel.dialogHost.visibleDialog.collectAsStateWithLifecycle()
    TunerSheet(
        tunerController = viewModel.tunerController,
        userPreferencesFlow = viewModel.userPreferences,
        isCovered = visibleDialog !is DialogType.Tuner,
        showDialog = viewModel.dialogHost::showDialog,
        onDismiss = onDismiss,
    )
}
