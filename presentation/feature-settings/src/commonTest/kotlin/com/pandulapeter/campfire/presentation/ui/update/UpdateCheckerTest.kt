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

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.update.UpdatePlatform
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.domain.api.update.CheckForUpdateUseCase
import com.pandulapeter.campfire.domain.api.update.UpdateCheckOutcome
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UpdateCheckerTest {

    private val preferences = MutableStateFlow<UserPreferences?>(testPreferences())
    private var answer = CompletableDeferred<UpdateCheckOutcome>()
    private var requestCount = 0

    private val checkForUpdate = object : CheckForUpdateUseCase {
        override suspend fun invoke(platform: UpdatePlatform, versionName: String, todayEpochDay: Long): UpdateCheckOutcome {
            requestCount++
            return answer.await()
        }
    }

    private val updateUserPreferences = object : UpdateUserPreferencesUseCase {
        override suspend fun invoke(update: (UserPreferences) -> UserPreferences) {
            preferences.value = preferences.value?.let(update)
        }
    }

    private fun CoroutineScope.checker(platform: UpdatePlatform? = UpdatePlatform.MACOS) = UpdateChecker(
        scope = this,
        checkForUpdate = checkForUpdate,
        updateUserPreferences = updateUserPreferences,
        userPreferences = preferences,
        platform = { platform },
        versionName = "5.8.2",
        todayEpochDay = { 20_428L },
    )

    @Test
    fun `a newer version answered is offered`() = runTest {
        val checker = backgroundScope.checker()
        checker.check()
        answer.complete(UpdateCheckOutcome.Answered("5.8.3"))
        runCurrent()

        assertEquals("5.8.3", checker.offeredVersion.value)
    }

    @Test
    fun `never more than one check is in flight`() = runTest {
        val checker = backgroundScope.checker()
        checker.check()
        runCurrent()
        checker.check()
        checker.check()
        runCurrent()

        assertEquals(1, requestCount)
    }

    @Test
    fun `a debug build never checks`() = runTest {
        backgroundScope.checker(platform = null).check()
        runCurrent()

        assertEquals(0, requestCount)
    }

    @Test
    fun `a launch marked as automated never checks for the rest of the process`() = runTest {
        val checker = backgroundScope.checker()
        checker.turnOffForThisRun()
        checker.check()
        runCurrent()
        checker.check()
        runCurrent()

        assertEquals(0, requestCount)
    }

    @Test
    fun `a dismissed version is remembered and is not offered by the next answer`() = runTest {
        val checker = backgroundScope.checker()
        checker.check()
        answer.complete(UpdateCheckOutcome.Answered("5.8.3"))
        runCurrent()
        checker.dismiss()
        runCurrent()

        assertEquals("5.8.3", preferences.value?.updateCheck?.dismissedVersion)
        assertNull(checker.offeredVersion.value)

        answer = CompletableDeferred(UpdateCheckOutcome.Answered("5.8.3"))
        checker.check()
        runCurrent()
        assertNull(checker.offeredVersion.value)
    }

    @Test
    fun `the switch turned off hides the offer`() = runTest {
        val checker = backgroundScope.checker()
        checker.check()
        answer.complete(UpdateCheckOutcome.Answered("5.8.3"))
        runCurrent()
        preferences.value = preferences.value?.copy(isUpdateCheckEnabled = false)
        runCurrent()

        assertNull(checker.offeredVersion.value)
    }
}
