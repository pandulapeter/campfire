/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncSummary
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings
import com.pandulapeter.campfire.presentation.resources.settings_group_sync
import com.pandulapeter.campfire.presentation.resources.settings_sync_files_did_not_fit
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.connectedSyncFakesOffering
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test

/** What the sync section says of a run that got to its end on a device with no room for some of its files. */
@OptIn(ExperimentalTestApi::class)
internal class SyncFullDeviceTest {

    @Test
    fun `a run the device had no room in says so beside the files that failed`() {
        val summary = SyncSummary(failed = listOf("backing.mp3"), isLocalStorageFull = true)
        runAppTest(
            window = TestWindow(width = 1100.dp, height = 800.dp),
            extraFakes = listOf(connectedSyncFakesOffering(listOf(SyncProviderId.DROPBOX), lastSummary = summary)),
        ) {
            tap(hasText(string(Res.string.settings)) and hasClickAction())
            tap(hasText(string(Res.string.settings_group_sync)) and hasClickAction())

            onNode(hasText(string(Res.string.settings_sync_files_did_not_fit), substring = true) and hasText("backing.mp3", substring = true)).assertExists()
        }
    }
}
