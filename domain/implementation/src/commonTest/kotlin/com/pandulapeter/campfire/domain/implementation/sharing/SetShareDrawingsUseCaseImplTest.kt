/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.sharing

import com.pandulapeter.campfire.data.model.share.SharingFailure
import com.pandulapeter.campfire.domain.implementation.SharedLinksRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SyncRepositoryStub
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SetShareDrawingsUseCaseImplTest {

    @Test
    fun `a changed choice asks for the run that brings the copy up to date and a failed one does not`() = runTest {
        listOf(null to 1, SharingFailure.NETWORK to 0).forEach { (answer, expectedRuns) ->
            var runs = 0
            val shares = object : SharedLinksRepositoryStub() {
                override suspend fun setDrawingsIncluded(shareId: String, isIncluded: Boolean) = answer
            }
            val sync = object : SyncRepositoryStub() {
                override fun scheduleSynchronization() {
                    runs++
                }
            }

            assertEquals(answer, SetShareDrawingsUseCaseImpl(shares, sync).invoke("share", isIncluded = true))
            assertEquals(expectedRuns, runs)
        }
    }
}
