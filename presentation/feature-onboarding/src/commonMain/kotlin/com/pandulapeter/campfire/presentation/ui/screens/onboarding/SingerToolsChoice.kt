/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.TunerSettings
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome
import com.pandulapeter.campfire.presentation.resources.onboarding_singer_tools_metronome
import com.pandulapeter.campfire.presentation.resources.onboarding_singer_tools_scales
import com.pandulapeter.campfire.presentation.resources.onboarding_singer_tools_title
import com.pandulapeter.campfire.presentation.resources.onboarding_singer_tools_tuner
import com.pandulapeter.campfire.presentation.resources.scales
import com.pandulapeter.campfire.presentation.resources.tuner
import com.pandulapeter.campfire.presentation.ui.components.SwitchListItem
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSubsection
import com.pandulapeter.campfire.presentation.ui.state.SingerTools

/**
 * The tools somebody who only sings may have no use for: Settings' own Features switches, described by what they do for a
 * voice rather than for an instrument.
 */
@Composable
internal fun SingerToolsChoice(
    modifier: Modifier = Modifier,
    tools: SingerTools,
    isEnabled: Boolean,
    onMetronomeChanged: (Boolean) -> Unit,
    onTunerChanged: (Boolean) -> Unit,
    onScalesChanged: (Boolean) -> Unit,
) = SettingsSubsection(
    modifier = modifier,
    title = stringResource(Res.string.onboarding_singer_tools_title),
    shouldApplyPadding = false,
    controlGap = 0.dp,
) {
    SwitchListItem(
        title = stringResource(Res.string.metronome),
        description = stringResource(Res.string.onboarding_singer_tools_metronome),
        isChecked = tools.isMetronomeEnabled,
        isEnabled = isEnabled,
        onCheckedChange = onMetronomeChanged,
    )
    SwitchListItem(
        title = stringResource(Res.string.tuner),
        description = stringResource(Res.string.onboarding_singer_tools_tuner),
        isChecked = tools.isTunerEnabled,
        isEnabled = isEnabled,
        onCheckedChange = onTunerChanged,
    )
    SwitchListItem(
        title = stringResource(Res.string.scales),
        description = stringResource(Res.string.onboarding_singer_tools_scales),
        isChecked = tools.areScalesEnabled,
        isEnabled = isEnabled,
        onCheckedChange = onScalesChanged,
    )
}

/**
 * Wraps [onChanged], "I only sing" being flipped, with the [tools] as they were when it was switched on, which switching
 * it off again brings back. Somebody who was only singing when the onboarding opened has none to bring back, and keeps
 * the switches they have.
 */
@Composable
internal fun rememberOnlySingingChange(
    tools: SingerTools,
    onChanged: (isOnlySinging: Boolean, playerTools: SingerTools?) -> Unit,
): (Boolean) -> Unit {
    var playerTools by rememberSaveable(stateSaver = SingerToolsSaver) { mutableStateOf<SingerTools?>(null) }
    return { isOnlySinging ->
        onChanged(isOnlySinging, playerTools.takeUnless { isOnlySinging })
        playerTools = tools.takeIf { isOnlySinging }
    }
}

private val SingerToolsSaver = mapSaver<SingerTools?>(
    save = { tools ->
        tools?.let {
            mapOf(
                "isMetronomeEnabled" to it.isMetronomeEnabled,
                "isTunerEnabled" to it.isTunerEnabled,
                "tunerMode" to it.tunerMode.name,
                "areScalesEnabled" to it.areScalesEnabled,
            )
        }.orEmpty()
    },
    restore = { saved ->
        SingerTools(
            isMetronomeEnabled = saved["isMetronomeEnabled"] as Boolean,
            isTunerEnabled = saved["isTunerEnabled"] as Boolean,
            tunerMode = TunerSettings.Mode.valueOf(saved["tunerMode"] as String),
            areScalesEnabled = saved["areScalesEnabled"] as Boolean,
        )
    },
)
