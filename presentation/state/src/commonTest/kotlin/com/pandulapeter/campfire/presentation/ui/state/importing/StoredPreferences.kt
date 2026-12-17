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
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.domain.api.preferences.GetUserPreferencesUseCase
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlin.time.Duration

/** The device's preferences in memory, which outlive the processes a test starts one after the other, as the file does. */
internal class StoredPreferences {

    val preferences = MutableStateFlow(testPreferences())

    /** What has reached the storage, which the repository writes after it has published a change, and not for one that changes nothing. */
    var written = preferences.value
        private set

    /** How long a write takes. */
    var writeDuration = Duration.ZERO

    fun unfinishedImportMark() = UnfinishedImportMark(
        getUserPreferences = object : GetUserPreferencesUseCase {
            override fun invoke() = preferences.map<UserPreferences, DataState<UserPreferences>> { DataState.Idle(it) }
        },
        updateUserPreferences = object : UpdateUserPreferencesUseCase {
            override suspend fun invoke(update: (UserPreferences) -> UserPreferences) {
                val changed = update(preferences.value)
                if (changed == preferences.value) return
                preferences.value = changed
                delay(writeDuration)
                written = changed
            }
        },
    )
}
