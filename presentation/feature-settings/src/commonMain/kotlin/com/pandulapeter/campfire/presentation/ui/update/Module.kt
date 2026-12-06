/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.update

import com.pandulapeter.campfire.domain.api.preferences.GetUserPreferencesUseCase
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.domain.api.update.CheckForUpdateUseCase
import com.pandulapeter.campfire.presentation.ApplicationScope
import com.pandulapeter.campfire.presentation.CAMPFIRE_VERSION_NAME
import com.pandulapeter.campfire.presentation.ui.platform.appBuild
import com.pandulapeter.campfire.presentation.ui.platform.isDebugBuild
import kotlinx.coroutines.flow.map
import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Module
import org.koin.core.annotation.Single
import kotlin.time.Clock

@Module
@ComponentScan
object PresentationSettingsModule {

    /**
     * Built here rather than declared on the class, since the build, the version, and the clock are what its tests
     * replace. The app's own scope, so that a request outlives the activity that started it.
     */
    @Single
    internal fun updateChecker(
        scope: ApplicationScope,
        checkForUpdate: CheckForUpdateUseCase,
        updateUserPreferences: UpdateUserPreferencesUseCase,
        getUserPreferences: GetUserPreferencesUseCase,
    ): UpdateChecker = UpdateChecker(
        scope = scope,
        checkForUpdate = checkForUpdate,
        updateUserPreferences = updateUserPreferences,
        userPreferences = getUserPreferences().map { it.data },
        platform = { if (isDebugBuild) null else updatePlatformOf(appBuild) },
        versionName = CAMPFIRE_VERSION_NAME,
        todayEpochDay = { Clock.System.now().toEpochMilliseconds().floorDiv(MILLIS_PER_DAY) },
    )

    private const val MILLIS_PER_DAY = 24 * 60 * 60 * 1000L
}
