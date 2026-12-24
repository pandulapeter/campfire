/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.update

import com.pandulapeter.campfire.data.model.update.LatestVersionAnswer
import com.pandulapeter.campfire.data.model.update.UpdatePlatform
import com.pandulapeter.campfire.data.repository.api.UpdateCheckRepository
import com.pandulapeter.campfire.data.repository.api.UserPreferencesRepository
import com.pandulapeter.campfire.domain.api.update.CheckForUpdateUseCase
import com.pandulapeter.campfire.domain.api.update.UpdateCheckOutcome
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Factory

/** Asks the switch and the day again rather than trusting the caller, so that nothing is asked that the rules forbid. */
@Factory
internal class CheckForUpdateUseCaseImpl(
    private val updateCheckRepository: UpdateCheckRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
) : CheckForUpdateUseCase {

    override suspend operator fun invoke(platform: UpdatePlatform, versionName: String, todayEpochDay: Long): UpdateCheckOutcome {
        val preferences = userPreferencesRepository.loadUserPreferencesIfNeeded()
        if (preferences?.isUpdateCheckEnabled != true) return UpdateCheckOutcome.SwitchedOff
        if (preferences.updateCheck.lastEpochDay == todayEpochDay) return UpdateCheckOutcome.CheckedToday
        val answer = updateCheckRepository.loadLatestVersion(platform, versionName)
        if (answer == LatestVersionAnswer.Unreachable) return UpdateCheckOutcome.Unanswered
        // Any answer means the website has counted the request, so the day is stored even for one naming no version (a
        // version before its file exists would otherwise ask on every return to the app), and even if the caller has
        // gone meanwhile.
        withContext(NonCancellable) {
            userPreferencesRepository.updateUserPreferences { it.copy(updateCheck = it.updateCheck.copy(lastEpochDay = todayEpochDay)) }
        }
        return when (answer) {
            is LatestVersionAnswer.Version -> UpdateCheckOutcome.Answered(version = answer.version, minimumOs = answer.minimumOs)
            LatestVersionAnswer.NoVersion, LatestVersionAnswer.Unreachable -> UpdateCheckOutcome.NoVersion
        }
    }
}
