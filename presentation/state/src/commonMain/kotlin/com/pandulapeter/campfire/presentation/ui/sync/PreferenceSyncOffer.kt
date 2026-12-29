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

/**
 * Puts the Sync your settings sheet up over the screen an account was just connected on. Only while that is Settings or
 * the onboarding with nothing open over it: from the export screen the user is on the way to a link, and the consent may
 * be answered long after they moved on to a song or an editor.
 */
fun DialogHost.offerPreferenceSync(topDestination: CampfireDestination?) {
    if (topDestination == CampfireDestination.Settings || topDestination is CampfireDestination.Onboarding) {
        showIfNoneIsShown(DialogType.PreferenceSync)
    }
}
