/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.library

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.domain.implementation.TEST_PREFERENCES
import com.pandulapeter.campfire.domain.implementation.UserPreferencesRepositoryStub
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IsFirstRunUseCaseImplTest {

    private val unused = TEST_PREFERENCES.copy(isOnboardingPending = true)

    @Test
    fun `a first run stays one whatever is saved until it is settled`() = runTest {
        assertTrue(isFirstRun(unused))
        assertTrue(isFirstRun(unused.copy(fontScale = 1.5f)))
        assertFalse(isFirstRun(unused.copy(seenWhatsNewVersions = setOf("5.9.0"))))
    }

    @Test
    fun `an installation that owes no onboarding is not a first run`() = runTest {
        assertFalse(isFirstRun(unused.copy(isOnboardingPending = false)))
    }

    @Test
    fun `preferences that cannot be read are not a first run`() = runTest {
        assertFalse(isFirstRun(null))
    }

    private suspend fun isFirstRun(preferences: UserPreferences?) = IsFirstRunUseCaseImpl(
        object : UserPreferencesRepositoryStub() {
            override suspend fun loadUserPreferencesIfNeeded() = preferences
        },
    )()
}
