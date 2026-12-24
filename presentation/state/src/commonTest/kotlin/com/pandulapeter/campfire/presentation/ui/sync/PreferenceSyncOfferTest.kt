/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.sync

import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PreferenceSyncOfferTest {

    @Test
    fun `sharing the preferences is offered over Settings and the onboarding`() = runTest {
        listOf(CampfireDestination.Settings, CampfireDestination.Onboarding(isOpenedFromSettings = false)).forEach { destination ->
            val dialogHost = DialogHost(backgroundScope)

            dialogHost.offerPreferenceSync(topDestination = destination)

            assertEquals<DialogType?>(DialogType.PreferenceSync, dialogHost.visibleDialog.value)
        }
    }

    @Test
    fun `it is not offered over another screen nor in place of an open dialog`() = runTest {
        val dialogHost = DialogHost(backgroundScope)

        dialogHost.offerPreferenceSync(topDestination = CampfireDestination.Songs)
        assertEquals(null, dialogHost.visibleDialog.value)

        dialogHost.showDialog(DialogType.NewSong)
        dialogHost.offerPreferenceSync(topDestination = CampfireDestination.Settings)
        assertEquals<DialogType?>(DialogType.NewSong, dialogHost.visibleDialog.value)
    }
}
