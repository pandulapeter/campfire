/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.presentation.ui.songView.SECTION_GAP
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_section
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.visual_add_bars
import com.pandulapeter.campfire.presentation.ui.chart.AddSectionButton
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.EditorPlayersButton
import com.pandulapeter.campfire.presentation.ui.players.LocalWritingFor
import org.jetbrains.compose.resources.painterResource

/**
 * What stands at the end of the Visual pane's song: Add section, a lyric section of the kind picked
 * ([LyricSectionKindMenu], [onSectionAdded], Repeat chorus where [onChorusRepeated] is given), whatever the Backing
 * tracks switch says, Add beside it ([AddMenu]: a note, a tab, sheet music, each after the last part), and with the
 * backing ([isBarsOffered]) Add bars, a grid of bars for an intro, a solo, or an instrumental part. In the song editor ([LocalWritingFor]) its Shortcuts' Who it’s for ends the row, the same
 * button, since the Visual pane has no Shortcuts: who the parts added (here, in a part's sheet, a note) are written for.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddPartButtons(
    metadata: ChordProMetadata,
    onSectionAdded: (environment: String, label: String?) -> Unit,
    onChorusRepeated: (() -> Unit)?,
    onAdded: (PartAddition) -> Unit,
    isBarsOffered: Boolean,
) = FlowRow(
    modifier = Modifier.fillMaxWidth().padding(top = SECTION_GAP),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    LyricSectionKindMenu(
        button = { open ->
            FilledTonalButton(onClick = open) {
                Icon(modifier = Modifier.size(18.dp), painter = painterResource(Res.drawable.ic_add), contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(Res.string.backing_add_section))
            }
        },
        onPicked = onSectionAdded,
        onChorusRepeated = onChorusRepeated,
    )
    AddMenu(metadata = metadata, onAdded = onAdded)
    if (isBarsOffered) AddSectionButton(label = Res.string.visual_add_bars, onSectionAdded = { onAdded(PartAddition.Bars(it)) })
    LocalWritingFor.current?.let { EditorPlayersButton(modifier = Modifier.align(Alignment.CenterVertically), writingFor = it) }
}
