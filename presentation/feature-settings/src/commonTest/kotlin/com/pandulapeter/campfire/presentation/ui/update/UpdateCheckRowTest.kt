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

import com.pandulapeter.campfire.data.model.preferences.UpdateCheck
import kotlin.test.Test
import kotlin.test.assertEquals

class UpdateCheckRowTest {

    @Test
    fun `a newer version known is named even one dismissed with Later`() {
        val check = UpdateCheck(lastEpochDay = TODAY - 3, latestVersion = "5.8.3", dismissedVersion = "5.8.3", dismissedAtEpochMillis = 0)
        assertEquals(UpdateCheckRow.NewerVersion("5.8.3"), row(check))
    }

    @Test
    fun `a day already answered says the version is the latest and pressing sends nothing new`() {
        assertEquals(UpdateCheckRow.UpToDate, row(UpdateCheck(lastEpochDay = TODAY, latestVersion = "5.8.2")))
        assertEquals(UpdateCheckRow.UpToDate, row(UpdateCheck(lastEpochDay = TODAY)))
    }

    @Test
    fun `a day not yet answered offers the day’s request`() {
        assertEquals(UpdateCheckRow.NotCheckedToday, row(UpdateCheck(lastEpochDay = TODAY - 1, latestVersion = "5.8.2")))
        assertEquals(UpdateCheckRow.NotCheckedToday, row(UpdateCheck()))
    }

    @Test
    fun `a request in flight or unanswered says so`() {
        assertEquals(UpdateCheckRow.Checking, row(UpdateCheck(latestVersion = "5.8.3"), isChecking = true))
        assertEquals(UpdateCheckRow.Unanswered, row(UpdateCheck(), wasUnanswered = true))
    }

    private fun row(check: UpdateCheck, isChecking: Boolean = false, wasUnanswered: Boolean = false) = updateCheckRowOf(
        updateCheck = check,
        current = "5.8.2",
        todayEpochDay = TODAY,
        isChecking = isChecking,
        wasUnanswered = wasUnanswered,
    )

    private companion object {
        const val TODAY = 20_428L
    }
}
