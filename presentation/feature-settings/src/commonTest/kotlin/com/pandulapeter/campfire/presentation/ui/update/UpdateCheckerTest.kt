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
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class UpdateCheckerTest {

    private val preferences = MutableStateFlow<UserPreferences?>(testPreferences())
    private var answer = CompletableDeferred<UpdateCheckOutcome>()
    private var requestCount = 0
    private var now = Instant.fromEpochMilliseconds(20_428L * 24 * 60 * 60 * 1000)
    private val clock = object : Clock {
        override fun now() = now
    }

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

    private fun CoroutineScope.checker(platform: UpdatePlatform? = UpdatePlatform.MACOS, runningOs: String? = "15.8") = UpdateChecker(
        scope = this,
        checkForUpdate = checkForUpdate,
        updateUserPreferences = updateUserPreferences,
        userPreferences = preferences,
        platform = { platform },
        versionName = "5.8.2",
        operatingSystemVersion = { runningOs },
        clock = clock,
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
    fun `an answer no newer than the running version is neither offered nor named`() = runTest {
        val checker = backgroundScope.checker()
        checker.check()
        answer.complete(UpdateCheckOutcome.Answered("5.8.2"))
        runCurrent()

        assertNull(checker.offeredVersion.value)
        assertNull(checker.availableUpdate.value)
    }

    @Test
    fun `a version this operating system is too old for is only named and never offered`() = runTest {
        val checker = backgroundScope.checker(runningOs = "15.8")
        checker.check()
        answer.complete(UpdateCheckOutcome.Answered("5.8.3", minimumOs = "16.0"))
        runCurrent()

        assertNull(checker.offeredVersion.value)
        assertEquals(AvailableUpdate(version = "5.8.3", requiredOs = "16.0"), checker.availableUpdate.value)
    }

    @Test
    fun `a version is offered once the operating system it needs is installed`() = runTest {
        val checker = backgroundScope.checker(runningOs = "15.8")
        checker.check()
        answer.complete(UpdateCheckOutcome.Answered("5.8.3", minimumOs = "16.0"))
        runCurrent()
        val launchOnNewerSystem = backgroundScope.checker(runningOs = "16.0")
        runCurrent()

        assertEquals("5.8.3", launchOnNewerSystem.offeredVersion.value)
        assertEquals(AvailableUpdate(version = "5.8.3", requiredOs = null), launchOnNewerSystem.availableUpdate.value)
    }

    @Test
    fun `an answer naming no operating system replaces the one stored before it`() = runTest {
        val checker = backgroundScope.checker(runningOs = "15.8")
        checker.check()
        answer.complete(UpdateCheckOutcome.Answered("5.8.4", minimumOs = "16.0"))
        runCurrent()
        answer = CompletableDeferred(UpdateCheckOutcome.Answered("5.8.3"))
        checker.check()
        runCurrent()

        assertEquals("5.8.3", checker.offeredVersion.value)
    }

    @Test
    fun `a version said Later to is still named`() = runTest {
        val checker = backgroundScope.checker()
        checker.check()
        answer.complete(UpdateCheckOutcome.Answered("5.8.3"))
        runCurrent()
        checker.dismiss()
        runCurrent()

        assertEquals(AvailableUpdate(version = "5.8.3", requiredOs = null), checker.availableUpdate.value)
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
    fun `a version dismissed with Later is not offered again for three days`() = runTest {
        val checker = backgroundScope.checker()
        checker.check()
        answer.complete(UpdateCheckOutcome.Answered("5.8.3"))
        runCurrent()
        checker.dismiss()
        runCurrent()

        assertEquals("5.8.3", preferences.value?.updateCheck?.dismissedVersion)
        assertNull(checker.offeredVersion.value)

        now += 2.days
        answer = CompletableDeferred(UpdateCheckOutcome.Answered("5.8.3"))
        val nextLaunch = backgroundScope.checker()
        nextLaunch.check()
        runCurrent()
        assertNull(nextLaunch.offeredVersion.value)

        now += 1.days
        val launchAfterThreeDays = backgroundScope.checker()
        runCurrent()
        assertEquals("5.8.3", launchAfterThreeDays.offeredVersion.value)
    }

    @Test
    fun `a newer version than the one dismissed is offered at once`() = runTest {
        val checker = backgroundScope.checker()
        checker.check()
        answer.complete(UpdateCheckOutcome.Answered("5.8.3"))
        runCurrent()
        checker.dismiss()
        runCurrent()

        answer = CompletableDeferred(UpdateCheckOutcome.Answered("5.8.4"))
        checker.check()
        runCurrent()
        assertEquals("5.8.4", checker.offeredVersion.value)
    }

    @Test
    fun `a prompt put away without an answer is offered again by the next launch the same day`() = runTest {
        val checker = backgroundScope.checker()
        checker.check()
        answer.complete(UpdateCheckOutcome.Answered("5.8.3"))
        runCurrent()
        checker.hideForThisRun()
        runCurrent()

        assertNull(checker.offeredVersion.value)
        val nextLaunch = backgroundScope.checker()
        runCurrent()
        assertEquals("5.8.3", nextLaunch.offeredVersion.value)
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
