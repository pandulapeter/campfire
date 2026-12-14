/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_track_clear
import com.pandulapeter.campfire.presentation.resources.backing_track_every_beat
import com.pandulapeter.campfire.presentation.resources.backing_track_every_step
import com.pandulapeter.campfire.presentation.resources.backing_track_steps
import com.pandulapeter.campfire.presentation.resources.ic_clear
import com.pandulapeter.campfire.presentation.resources.ic_select_all
import com.pandulapeter.campfire.presentation.resources.ic_tap_tempo
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle
import org.jetbrains.compose.resources.painterResource

/**
 * A track sheet's Steps section: the track's current value, the value strip's ([StepStamps]), on every step or on every
 * beat, and Clear, so that a run of one value (hats on every eighth, a kick on every beat) or a starting point's busy
 * track to write anew is one action rather than a tap a cell. The value is named, never picked here: the strip sets it.
 * A value that does not sound (a rest or a hold) offers only Clear; on every beat only where it differs from on every
 * step ([canStampEveryBeat]).
 */
@Composable
internal fun TrackStepActions(
    stamp: BackingStep,
    instrument: BackingInstrument?,
    canStampEveryBeat: Boolean,
    onFilled: (isEveryBeat: Boolean) -> Unit,
    onCleared: () -> Unit,
) {
    SettingsSectionTitle(text = stringResource(Res.string.backing_track_steps))
    if (stamp != BackingStep.Rest && stamp != BackingStep.Hold) {
        val name = stepChoiceNameOf(stamp, instrument)
        ActionListItem(
            title = stringResource(Res.string.backing_track_every_step, name),
            icon = painterResource(Res.drawable.ic_select_all),
            isEmphasized = false,
            onClick = { onFilled(false) },
        )
        if (canStampEveryBeat) {
            ActionListItem(
                title = stringResource(Res.string.backing_track_every_beat, name),
                icon = painterResource(Res.drawable.ic_tap_tempo),
                isEmphasized = false,
                onClick = { onFilled(true) },
            )
        }
    }
    ActionListItem(
        title = stringResource(Res.string.backing_track_clear),
        icon = painterResource(Res.drawable.ic_clear),
        isEmphasized = false,
        onClick = onCleared,
    )
}
