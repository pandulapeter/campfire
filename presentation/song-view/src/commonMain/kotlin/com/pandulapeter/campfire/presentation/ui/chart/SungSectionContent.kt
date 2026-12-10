/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_grids_groove
import com.pandulapeter.campfire.presentation.resources.backing_groove
import com.pandulapeter.campfire.presentation.resources.backing_no_backing
import com.pandulapeter.campfire.presentation.resources.backing_own_bars
import com.pandulapeter.campfire.presentation.resources.backing_own_bars_description
import com.pandulapeter.campfire.presentation.resources.backing_section_times
import com.pandulapeter.campfire.presentation.resources.backing_section_times_automatic
import com.pandulapeter.campfire.presentation.resources.backing_sung_matching
import com.pandulapeter.campfire.presentation.resources.backing_sung_over_title
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.ui.components.RadioListItem
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsMessage
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle

/**
 * What a lyric section's sheet on the editor's Visual pane says of its backing: **Sung over** (No backing first, then
 * the grids it can be sung over, those its chords match first and saying so), and while it is sung over one, its
 * **Times** (Automatic first, naming the passes its chords take, then the counts a grid section offers) and its
 * **Groove** (a pill naming the directive's own, or the grid's, opening the
 * caller's picker); then **Bars of its own** where it has chords. Every pick is written at once and heard from the next
 * beat.
 *
 * @param grid The environment of the grid it is sung over, or null for none.
 * @param times The passes of it that play; [writtenTimes] its directive's `times`, null where it writes none.
 * @param groove The groove its directive names, or null where it plays its grid's.
 */
@Composable
internal fun SungSectionContent(
    choices: List<SungChoice>,
    grid: Int?,
    times: Int,
    writtenTimes: Int?,
    groove: String?,
    canHaveOwnBars: Boolean,
    onSungOver: (SungChoice?) -> Unit,
    onTimesChanged: (Int?) -> Unit,
    onGrooveClicked: () -> Unit,
    onOwnBars: () -> Unit,
) = Column {
    SettingsSectionTitle(text = stringResource(Res.string.backing_sung_over_title))
    SungOverChoices(choices = choices, grid = grid, onSungOver = onSungOver)
    AnimatedVisibility(visible = grid != null) {
        SungPlaying(times = times, writtenTimes = writtenTimes, groove = groove, onTimesChanged = onTimesChanged, onGrooveClicked = onGrooveClicked)
    }
    if (canHaveOwnBars) {
        SettingsMessage(modifier = Modifier.padding(top = 16.dp), text = stringResource(Res.string.backing_own_bars_description))
        SectionAction(
            modifier = Modifier.padding(horizontal = 16.dp),
            icon = Res.drawable.ic_add,
            label = Res.string.backing_own_bars,
            onClick = onOwnBars,
        )
    }
}

/** No backing, then a radio row for each grid it can be sung over, a matching one saying so. */
@Composable
private fun SungOverChoices(
    choices: List<SungChoice>,
    grid: Int?,
    onSungOver: (SungChoice?) -> Unit,
) = Column(modifier = Modifier.selectableGroup()) {
    RadioListItem(
        title = stringResource(Res.string.backing_no_backing),
        isSelected = grid == null,
        onSelected = { if (grid != null) onSungOver(null) },
    )
    val matching = stringResource(Res.string.backing_sung_matching)
    choices.forEach { choice ->
        RadioListItem(
            title = choice.name,
            description = matching.takeIf { choice.matchingTimes != null },
            isSelected = grid == choice.environment,
            onSelected = { if (grid != choice.environment) onSungOver(choice) },
        )
    }
}

/** The passes of the grid played in a row, automatic (null) or written, and the groove it plays in. */
@Composable
private fun SungPlaying(
    times: Int,
    writtenTimes: Int?,
    groove: String?,
    onTimesChanged: (Int?) -> Unit,
    onGrooveClicked: () -> Unit,
) = Column {
    SettingsSectionTitle(text = stringResource(Res.string.backing_section_times))
    SegmentedChoice(
        options = listOf(AUTOMATIC_TIMES to stringResource(Res.string.backing_section_times_automatic, times)) +
            passChoicesOf(writtenTimes ?: 1).map { count -> count to count.toString() },
        selected = writtenTimes ?: AUTOMATIC_TIMES,
        onSelected = { picked -> picked.takeUnless { it == AUTOMATIC_TIMES }.let { if (it != writtenTimes) onTimesChanged(it) } },
    )
    val grooveTitle = stringResource(Res.string.backing_groove)
    SettingsSectionTitle(text = grooveTitle)
    PickerChip(
        modifier = Modifier.padding(horizontal = 16.dp),
        text = groove ?: stringResource(Res.string.backing_grids_groove),
        onClickLabel = grooveTitle,
        onClick = onGrooveClicked,
    )
}

/** The segment standing for no `times` written: a count is never 0. */
private const val AUTOMATIC_TIMES = 0
