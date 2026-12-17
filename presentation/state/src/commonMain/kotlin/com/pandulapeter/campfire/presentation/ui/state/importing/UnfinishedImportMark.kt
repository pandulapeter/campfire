/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.importing

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.domain.api.preferences.GetUserPreferencesUseCase
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import kotlinx.coroutines.flow.first
import org.koin.core.annotation.Factory

/**
 * Whether an import would have been lost when the app's process last ended, kept in the device's preferences (never exported or
 * synced) rather than in the process's saved state, which only an Android process brought back has: the system ending
 * an app in the background, the app switcher, and a closed tab all look like a fresh start, and each of them can leave
 * a library holding the first half of an import. Set by [ImportBatches] while any batch is at risk
 * ([ImportRequest.isAtRisk]), one still waiting for another to be over included, and cleared by a desktop quit, which
 * lets a write finish and drops a review on purpose ([ImportWork.settleBeforeExit]).
 *
 * A process that ends between the last file written and the mark being cleared is told about an import it finished;
 * opening the files again then imports nothing twice, since what the library already holds is skipped.
 */
@Factory
class UnfinishedImportMark(
    private val getUserPreferences: GetUserPreferencesUseCase,
    private val updateUserPreferences: UpdateUserPreferencesUseCase,
) {

    /** Whether the mark is set, once the preferences are read; false where they could not be. */
    suspend fun isSet() = getUserPreferences().first { it !is DataState.Loading }.data?.isImportUnfinished == true

    /** Writes the mark where it changes, which the import's stages do only a few times each. */
    suspend fun set(isUnfinished: Boolean) = updateUserPreferences { it.copy(isImportUnfinished = isUnfinished) }
}
