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

import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistDeletionController
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistDeletionUseCases

/** The view model's [SetlistDeletionController], over the holders built before it. */
internal fun CampfireViewModel.setlistDeletionController(useCases: SetlistDeletionUseCases) = SetlistDeletionController(
    messageSink = messageSink,
    stopReordering = { if (setlistsController.reorderingSetlistFileName == it) setlistsController.reorderingSetlistFileName = null },
    followReportedFileNames = importReportState::followReportedFileNames,
    useCases = useCases,
)
