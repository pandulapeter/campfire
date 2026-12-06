/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalTime::class)

package com.pandulapeter.campfire.presentation.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.data.model.sync.LibraryMovedNotice
import com.pandulapeter.campfire.presentation.localization.currentLanguage
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_cloud
import com.pandulapeter.campfire.presentation.resources.settings_sync_library_moved
import com.pandulapeter.campfire.presentation.resources.settings_sync_library_moved_keep
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.platform.calendarLocale
import com.pandulapeter.campfire.presentation.ui.settingsPage.AnimatedSettingsRow
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsMessage
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.painterResource
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * Another device's note that it moved the library to another service, under the account, with the way to keep syncing
 * here anyway. It comes and goes with the note, as the deletion questions do.
 */
@Composable
internal fun ColumnScope.LibraryMovedSettings(
    notice: LibraryMovedNotice?,
    onKeepSyncing: () -> Unit,
) = AnimatedSettingsRow(value = notice) { shown ->
    Column {
        SettingsMessage(
            text = textResource(Res.string.settings_sync_library_moved, rememberMovedOnText(shown.movedAt)),
            isAnnounced = true,
        )
        ActionListItem(
            title = stringResource(Res.string.settings_sync_library_moved_keep),
            icon = painterResource(Res.drawable.ic_cloud),
            isEmphasized = false,
            onClick = onKeepSyncing,
        )
    }
}

/**
 * The day of [movedAt] on this device's calendar, written the way the app's language writes a date. The formatter counts
 * in UTC midnights, so the local day goes in as one, as the shared links' days do.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun rememberMovedOnText(movedAt: Long): String {
    val languageCode = currentLanguage.value.code
    val locale = remember(languageCode) { calendarLocale(languageCode) }
    val formatter = remember { DatePickerDefaults.dateFormatter() }
    val day = remember(movedAt) { Instant.fromEpochMilliseconds(movedAt).toLocalDateTime(TimeZone.currentSystemDefault()).date }
    return formatter.formatDate(day.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds(), locale) ?: day.toString()
}
