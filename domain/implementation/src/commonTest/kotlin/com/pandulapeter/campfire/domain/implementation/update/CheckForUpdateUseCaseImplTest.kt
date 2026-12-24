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

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.update.LatestVersionAnswer
import com.pandulapeter.campfire.data.model.update.UpdatePlatform
import com.pandulapeter.campfire.data.repository.api.UpdateCheckRepository
import com.pandulapeter.campfire.domain.api.update.UpdateCheckOutcome
import com.pandulapeter.campfire.domain.implementation.TEST_PREFERENCES
import com.pandulapeter.campfire.domain.implementation.UserPreferencesRepositoryStub
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CheckForUpdateUseCaseImplTest {

    private var preferences = TEST_PREFERENCES
    private val requests = mutableListOf<Pair<UpdatePlatform, String>>()
    private var answer: LatestVersionAnswer = LatestVersionAnswer.Version("5.8.3")

    private val useCase = CheckForUpdateUseCaseImpl(
        updateCheckRepository = object : UpdateCheckRepository {
            override suspend fun loadLatestVersion(platform: UpdatePlatform, versionName: String): LatestVersionAnswer {
                requests += platform to versionName
                return answer
            }
        },
        userPreferencesRepository = object : UserPreferencesRepositoryStub() {
            override suspend fun loadUserPreferencesIfNeeded() = preferences

            override suspend fun updateUserPreferences(transform: (UserPreferences) -> UserPreferences) {
                preferences = transform(preferences)
            }
        },
    )

    @Test
    fun `an answer is stored as the day and a second check that day asks nothing`() = runTest {
        assertEquals(UpdateCheckOutcome.Answered("5.8.3"), useCase(UpdatePlatform.IOS, "5.8.2", todayEpochDay = DAY))
        assertEquals(UpdateCheckOutcome.CheckedToday, useCase(UpdatePlatform.IOS, "5.8.2", todayEpochDay = DAY))

        assertEquals(listOf(UpdatePlatform.IOS to "5.8.2"), requests)
        assertEquals(DAY, preferences.updateCheck.lastEpochDay)
    }

    @Test
    fun `the oldest operating system the version installs on is handed on`() = runTest {
        answer = LatestVersionAnswer.Version("5.8.3", minimumOs = "16.0")

        assertEquals(UpdateCheckOutcome.Answered("5.8.3", minimumOs = "16.0"), useCase(UpdatePlatform.IOS, "5.8.2", todayEpochDay = DAY))
    }

    @Test
    fun `the next UTC day asks again`() = runTest {
        useCase(UpdatePlatform.LINUX, "5.8.2", todayEpochDay = DAY)
        useCase(UpdatePlatform.LINUX, "5.8.2", todayEpochDay = DAY + 1)

        assertEquals(2, requests.size)
        assertEquals(DAY + 1, preferences.updateCheck.lastEpochDay)
    }

    @Test
    fun `a request no answer reached does not store the day so the next check asks again`() = runTest {
        answer = LatestVersionAnswer.Unreachable
        assertEquals(UpdateCheckOutcome.Unanswered, useCase(UpdatePlatform.WINDOWS, "5.8.2", todayEpochDay = DAY))
        assertNull(preferences.updateCheck.lastEpochDay)

        answer = LatestVersionAnswer.Version("5.8.3")
        assertEquals(UpdateCheckOutcome.Answered("5.8.3"), useCase(UpdatePlatform.WINDOWS, "5.8.2", todayEpochDay = DAY))
        assertEquals(2, requests.size)
    }

    @Test
    fun `an answer naming no version stores the day so that day asks nothing more`() = runTest {
        answer = LatestVersionAnswer.NoVersion
        assertEquals(UpdateCheckOutcome.NoVersion, useCase(UpdatePlatform.IOS, "5.8.4", todayEpochDay = DAY))
        assertEquals(UpdateCheckOutcome.CheckedToday, useCase(UpdatePlatform.IOS, "5.8.4", todayEpochDay = DAY))

        assertEquals(1, requests.size)
        assertEquals(DAY, preferences.updateCheck.lastEpochDay)
    }

    @Test
    fun `nothing is asked while the switch is off`() = runTest {
        preferences = preferences.copy(isUpdateCheckEnabled = false)

        assertEquals(UpdateCheckOutcome.SwitchedOff, useCase(UpdatePlatform.ANDROID, "5.8.2", todayEpochDay = DAY))
        assertEquals(emptyList(), requests)
        assertNull(preferences.updateCheck.lastEpochDay)
    }

    private companion object {
        const val DAY = 20_428L
    }
}
