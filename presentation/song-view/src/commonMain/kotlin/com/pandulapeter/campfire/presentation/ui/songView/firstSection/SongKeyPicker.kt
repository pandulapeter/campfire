/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.firstSection

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_dock_key
import com.pandulapeter.campfire.presentation.resources.song_details_key_sounding
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip
import com.pandulapeter.campfire.presentation.ui.components.nameStyle

/**
 * The key a song is heard in, picked by its name: the transposition the stepper beside it ([TranspositionControls]) sets
 * a semitone at a time. The chips stand still whatever is picked and whatever capo is on, since the same twelve keys are
 * offered in the same order.
 *
 * @param namesShapes Whether the stepper names the key of the shapes fingered above a capo, so that the two differ and
 *   the title says that these are the keys that sound.
 * @param onPicked Told the place in [choices] of the key picked, the marked one too: a key picked and at once the old one
 *   again is still marked as the old one.
 */
@Composable
fun SongKeyPicker(
    modifier: Modifier = Modifier,
    choices: List<SongKeyChoice>,
    transposition: Int,
    namesShapes: Boolean,
    onPicked: (index: Int) -> Unit,
) = Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    Crossfade(targetState = namesShapes) { isSounding ->
        Text(
            text = stringResource(if (isSounding) Res.string.song_details_key_sounding else Res.string.song_details_dock_key),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
    FlowRow(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val placement = Modifier.animatePlacement(MaterialTheme.motionScheme.defaultSpatialSpec())
        choices.forEachIndexed { index, choice ->
            SelectableChip(
                modifier = placement,
                isSelected = choice.transposition == transposition,
                role = Role.RadioButton,
                onClick = { onPicked(index) },
            ) { contentColor ->
                Text(
                    text = choice.key,
                    style = nameStyle(choice.key, MaterialTheme.typography.labelLarge),
                    color = contentColor,
                )
            }
        }
    }
}
