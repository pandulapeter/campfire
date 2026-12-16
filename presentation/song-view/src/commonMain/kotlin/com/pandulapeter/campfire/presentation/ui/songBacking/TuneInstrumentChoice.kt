/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songBacking

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_scale_notes
import com.pandulapeter.campfire.presentation.resources.instrument_choose
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import com.pandulapeter.campfire.presentation.ui.workbench.instrumentNameOf
import org.jetbrains.compose.resources.painterResource

/**
 * What plays an ABC tune's melody ([selected]), in the header of its styles sheet: a [PickerChip] naming it, opening a
 * dropdown of every melodic instrument a style can play, another one picked handed to [onPicked].
 */
@Composable
internal fun TuneInstrumentChoice(
    modifier: Modifier = Modifier,
    selected: BackingInstrument,
    onPicked: (BackingInstrument) -> Unit,
) = OverflowMenu(
    modifier = modifier,
    button = { open ->
        PickerChip(
            text = instrumentNameOf(selected),
            onClickLabel = stringResource(Res.string.instrument_choose),
            icon = painterResource(Res.drawable.ic_scale_notes),
            onClick = open,
        )
    },
) { select ->
    BackingInstrument.entries.filterNot { it.isDrum }.forEach { instrument ->
        CampfireMenuItem(
            text = { Text(instrumentNameOf(instrument)) },
            onClick = { select { if (instrument != selected) onPicked(instrument) } },
        )
    }
}
