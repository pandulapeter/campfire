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

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.CAMPFIRE_VERSION_NAME
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.app_update_new_version
import com.pandulapeter.campfire.presentation.resources.app_update_update
import com.pandulapeter.campfire.presentation.resources.ic_update
import com.pandulapeter.campfire.presentation.resources.settings_check_for_updates
import com.pandulapeter.campfire.presentation.resources.settings_check_for_updates_checking
import com.pandulapeter.campfire.presentation.resources.settings_check_for_updates_daily
import com.pandulapeter.campfire.presentation.resources.settings_check_for_updates_latest
import com.pandulapeter.campfire.presentation.resources.settings_check_for_updates_unanswered
import com.pandulapeter.campfire.presentation.ui.platform.appBuild
import com.pandulapeter.campfire.presentation.ui.settingsPage.AnimatedSettingsRow
import com.pandulapeter.campfire.presentation.ui.update.LocalUpdateChecker
import com.pandulapeter.campfire.presentation.ui.update.UpdateCheckRow
import com.pandulapeter.campfire.presentation.ui.update.updateCheckRowOf
import com.pandulapeter.campfire.presentation.ui.update.updatePageUrl
import org.jetbrains.compose.resources.painterResource

/**
 * About's Check for updates, after the version it checks: the day's request sent at once, never a second one on a day
 * that had an answer, whose result it says instead ([updateCheckRowOf]); a newer version found, it names it and opens the
 * build's store page. Only where a request can be sent ([com.pandulapeter.campfire.presentation.ui.update.UpdateChecker.canCheck])
 * and the Update check switch is on, which it never goes around.
 */
@Composable
internal fun ColumnScope.UpdateCheckListItem(
    userPreferences: UserPreferences?,
    urlOpener: (String) -> Unit,
) {
    val updateChecker = LocalUpdateChecker.current
    val shown = updateChecker?.takeIf { it.canCheck }?.let { checker -> userPreferences?.takeIf { it.isUpdateCheckEnabled }?.let { checker to it } }
    AnimatedSettingsRow(value = shown) { (updateChecker, userPreferences) ->
        val isChecking by updateChecker.isCheckingNow.collectAsStateWithLifecycle()
        val wasUnanswered by updateChecker.wasUnanswered.collectAsStateWithLifecycle()
        val row = updateCheckRowOf(
            updateCheck = userPreferences.updateCheck,
            current = CAMPFIRE_VERSION_NAME,
            todayEpochDay = updateChecker.todayEpochDay,
            isChecking = isChecking,
            wasUnanswered = wasUnanswered,
        )
        val storeUrl = updatePageUrl(appBuild)
        LinkListItem(
            title = stringResource(if (row is UpdateCheckRow.NewerVersion) Res.string.app_update_update else Res.string.settings_check_for_updates),
            description = when (row) {
                is UpdateCheckRow.NewerVersion -> textResource(Res.string.app_update_new_version, row.version)
                UpdateCheckRow.Checking -> stringResource(Res.string.settings_check_for_updates_checking)
                UpdateCheckRow.Unanswered -> stringResource(Res.string.settings_check_for_updates_unanswered)
                UpdateCheckRow.UpToDate -> stringResource(Res.string.settings_check_for_updates_latest)
                UpdateCheckRow.NotCheckedToday -> stringResource(Res.string.settings_check_for_updates_daily)
            },
            icon = painterResource(Res.drawable.ic_update),
            isEnabled = row != UpdateCheckRow.Checking,
            onClick = if (row is UpdateCheckRow.NewerVersion && storeUrl != null) {
                {
                    println("Update check: store page opened from Settings")
                    urlOpener(storeUrl)
                }
            } else {
                updateChecker::checkNow
            },
        )
    }
}
