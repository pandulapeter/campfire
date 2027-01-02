/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.app_update_new_version
import com.pandulapeter.campfire.presentation.resources.app_update_requires_os
import com.pandulapeter.campfire.presentation.resources.app_update_update
import com.pandulapeter.campfire.presentation.resources.ic_update
import com.pandulapeter.campfire.presentation.ui.platform.appBuild
import com.pandulapeter.campfire.presentation.ui.settingsPage.AnimatedSettingsRow
import com.pandulapeter.campfire.presentation.ui.update.LocalUpdateChecker
import com.pandulapeter.campfire.presentation.ui.update.operatingSystemName
import com.pandulapeter.campfire.presentation.ui.platform.updatePageUrl
import org.jetbrains.compose.resources.painterResource

/**
 * About's Update, after the version it replaces: there only while a newer version is known, which it names, opening the
 * build's store page. It asks nothing itself and ignores Later, being the way back to an update the prompt rests for.
 * Where this device's operating system is too old for that version it says which one is needed and opens nothing, since
 * the store would only refuse; this row is the one place that says so. Only where a request can be sent
 * ([com.pandulapeter.campfire.presentation.ui.update.UpdateChecker.canCheck]) and the Update check switch is on, which
 * hides a version already found.
 */
@Composable
internal fun ColumnScope.UpdateListItem(
    urlOpener: (String) -> Unit,
) {
    val storeUrl = updatePageUrl(appBuild)
    val update = LocalUpdateChecker.current
        ?.takeIf { storeUrl != null && it.canCheck }
        ?.availableUpdate?.collectAsStateWithLifecycle()?.value
    AnimatedSettingsRow(value = update) { (version, requiredOs) ->
        LinkListItem(
            title = stringResource(Res.string.app_update_update),
            description = if (requiredOs == null) {
                textResource(Res.string.app_update_new_version, version)
            } else {
                textResource(Res.string.app_update_requires_os, version, operatingSystemName(appBuild, requiredOs))
            },
            icon = painterResource(Res.drawable.ic_update),
            onClick = if (requiredOs == null) {
                {
                    println("Update check: store page opened from Settings")
                    storeUrl?.let(urlOpener)
                }
            } else {
                null
            },
        )
    }
}
