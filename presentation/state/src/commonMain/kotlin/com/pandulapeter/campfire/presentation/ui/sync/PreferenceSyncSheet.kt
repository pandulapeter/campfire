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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory
import com.pandulapeter.campfire.data.model.preferences.PreferenceSync
import com.pandulapeter.campfire.presentation.localization.listSeparator
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_cloud
import com.pandulapeter.campfire.presentation.resources.ic_devices
import com.pandulapeter.campfire.presentation.resources.preference_sync_description
import com.pandulapeter.campfire.presentation.resources.preference_sync_footer
import com.pandulapeter.campfire.presentation.resources.preference_sync_question
import com.pandulapeter.campfire.presentation.resources.preference_sync_switch
import com.pandulapeter.campfire.presentation.resources.preference_sync_title
import com.pandulapeter.campfire.presentation.resources.preference_sync_use_device
import com.pandulapeter.campfire.presentation.resources.preference_sync_use_shared
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.components.SwitchListItem
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.settingsPage.AnimatedSettingsRow
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsMessage
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import org.jetbrains.compose.resources.painterResource

/**
 * Whether this device shares its preferences with the others of its cloud folder, and which: a switch per
 * [PreferenceCategory] under the one for them all, and between them, while this device and the folder disagree, the
 * question which of the two to use.
 */
@Composable
fun PreferenceSyncSheet(
    preferencesController: PreferencesController,
    onDismiss: () -> Unit,
) {
    val userPreferences by preferencesController.userPreferences.collectAsStateWithLifecycle()
    val sync = userPreferences?.preferenceSync ?: PreferenceSync()
    CampfireBottomSheet(
        title = stringResource(Res.string.preference_sync_title),
        onDismiss = onDismiss,
    ) { contentPadding ->
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .fadingTopEdge(scrollState, sheetContainerColor())
                .bounceVerticalScroll(scrollState)
                .padding(contentPadding),
        ) {
            SwitchListItem(
                title = stringResource(Res.string.preference_sync_switch),
                description = stringResource(Res.string.preference_sync_description),
                isChecked = sync.isEnabled,
                onCheckedChange = preferencesController::setPreferenceSyncEnabled,
            )
            AnimatedSettingsRow(value = sync.undecided.takeIf { sync.isQuestionPending }) { undecided ->
                PreferenceSyncQuestion(undecided = undecided, onAnswered = preferencesController::answerPreferenceSync)
            }
            AnimatedSettingsRow(isVisible = sync.isEnabled) {
                Column {
                    PreferenceCategory.entries.forEach { category ->
                        SwitchListItem(
                            title = stringResource(category.label),
                            description = category.description?.let { stringResource(it) },
                            isChecked = category in sync.selected,
                            onCheckedChange = { preferencesController.setPreferenceCategorySynced(category, it) },
                        )
                    }
                    SettingsMessage(text = stringResource(Res.string.preference_sync_footer))
                }
            }
        }
    }
}

@Composable
private fun PreferenceSyncQuestion(
    undecided: Set<PreferenceCategory>,
    onAnswered: (PreferenceSync.Answer) -> Unit,
) = Column {
    val names = PreferenceCategory.entries.filter { it in undecided }.map { stringResource(it.label) }
    SettingsMessage(text = textResource(Res.string.preference_sync_question, names.joinToString(listSeparator())), isAnnounced = true)
    ActionListItem(
        title = stringResource(Res.string.preference_sync_use_shared),
        icon = painterResource(Res.drawable.ic_cloud),
        onClick = { onAnswered(PreferenceSync.Answer.USE_SHARED) },
    )
    ActionListItem(
        title = stringResource(Res.string.preference_sync_use_device),
        icon = painterResource(Res.drawable.ic_devices),
        onClick = { onAnswered(PreferenceSync.Answer.USE_THIS_DEVICE) },
    )
}
