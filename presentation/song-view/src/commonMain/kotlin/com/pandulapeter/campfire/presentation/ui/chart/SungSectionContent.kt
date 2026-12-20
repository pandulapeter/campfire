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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.localization.grouped
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add
import com.pandulapeter.campfire.presentation.resources.backing_new_bars
import com.pandulapeter.campfire.presentation.resources.backing_no_backing
import com.pandulapeter.campfire.presentation.resources.backing_section_times
import com.pandulapeter.campfire.presentation.resources.backing_section_times_automatic
import com.pandulapeter.campfire.presentation.resources.backing_sung_matching
import com.pandulapeter.campfire.presentation.resources.backing_sung_over_title
import com.pandulapeter.campfire.presentation.resources.backing_sung_similar
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.visual_content_tab_for
import com.pandulapeter.campfire.presentation.resources.visual_content_tune_for
import com.pandulapeter.campfire.presentation.ui.components.RadioListItem
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle

/**
 * What a lyric section's sheet on the editor's Visual pane says of its backing: **Sung over** (No backing first, then
 * the grids it can be sung over, those its chords match first and saying so, then those they come close to, saying how
 * many chords differ), and while it is sung over one, its
 * **Times** (Automatic first, naming the passes its chords take, then the counts a grid section offers; its style is
 * picked from the style chip on its head). Right under the choices, where it has chords ([hasChords]), what makes it
 * bars: while it plays nothing **Add backing**, the head's chip's action, and while it plays something **New bars from
 * this part's chords** ([onNewBars], for this part alone, the bars it played kept as a choice), new bars named first
 * ([NewBarsNameSheet], on [name]). Every pick is written at once and heard from the next beat.
 *
 * @param sungOver The grid or the tab it is sung over, or null for none.
 * @param times The passes of it that play; [writtenTimes] its directive's `times`, null where it writes none.
 */
@Composable
internal fun SungSectionContent(
    choices: List<SungChoice>,
    sungOver: SungTarget?,
    times: Int,
    writtenTimes: Int?,
    hasChords: Boolean,
    name: String,
    onSungOver: (SungChoice?) -> Unit,
    onTimesChanged: (Int?) -> Unit,
    onBackingAdded: (label: String) -> Unit,
    onNewBars: (label: String) -> Unit,
) = Column {
    // What the name sheet names: Add backing's bars, or New bars.
    var naming by rememberSaveable { mutableStateOf<Boolean?>(null) }
    naming?.let { isNew ->
        NewBarsNameSheet(name = name, onNamed = if (isNew) onNewBars else onBackingAdded, onDismiss = { naming = null })
    }
    SettingsSectionTitle(text = stringResource(Res.string.backing_sung_over_title))
    SungOverChoices(choices = choices, sungOver = sungOver, onSungOver = onSungOver)
    BarsAction(
        isShown = hasChords,
        isPlaying = sungOver != null,
        // Bars its chords match are what Add backing plays, so there is nothing new to name.
        onBackingAdded = if (choices.any { it.matchingTimes != null && !it.isTab && !it.isTune }) ({ onBackingAdded(name) }) else ({ naming = false }),
        onNewBars = { naming = true },
    )
    AnimatedVisibility(visible = sungOver != null) {
        SungTimes(times = times, writtenTimes = writtenTimes, onTimesChanged = onTimesChanged)
    }
}

/**
 * The one button under the choices that makes bars of the part's chords: Add backing while it plays nothing, New bars
 * while it plays something, one turning into the other as a pick changes which (a crossfade in one place, never two
 * buttons). None without chords.
 */
@Composable
private fun BarsAction(isShown: Boolean, isPlaying: Boolean, onBackingAdded: () -> Unit, onNewBars: () -> Unit) = AnimatedVisibility(visible = isShown) {
    AnimatedContent(targetState = isPlaying, transitionSpec = { fadeIn() togetherWith fadeOut() using SizeTransform(clip = false) }) { isNew ->
        Box(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
            SectionAction(
                icon = Res.drawable.ic_add,
                label = if (isNew) Res.string.backing_new_bars else Res.string.backing_add,
                onClick = if (isNew) onNewBars else onBackingAdded,
            )
        }
    }
}

/** No backing, then a radio row for each grid, tab, or tune it can be sung over, a matching one saying so. */
@Composable
private fun SungOverChoices(
    choices: List<SungChoice>,
    sungOver: SungTarget?,
    onSungOver: (SungChoice?) -> Unit,
) = Column(modifier = Modifier.selectableGroup()) {
    RadioListItem(
        title = stringResource(Res.string.backing_no_backing),
        isSelected = sungOver == null,
        onSelected = { if (sungOver != null) onSungOver(null) },
    )
    val matching = stringResource(Res.string.backing_sung_matching)
    choices.forEach { choice ->
        RadioListItem(
            title = when {
                choice.isTab -> textResource(Res.string.visual_content_tab_for, choice.title)
                choice.isTune -> textResource(Res.string.visual_content_tune_for, choice.title)
                else -> choice.title
            },
            description = if (choice.matchingTimes != null) {
                matching
            } else {
                choice.differences?.let { pluralTextResource(Res.plurals.backing_sung_similar, it, it.grouped()) }
            },
            isSelected = sungOver == choice.target,
            onSelected = { if (sungOver != choice.target) onSungOver(choice) },
        )
    }
}

/** The passes of the grid played in a row, automatic (null) or written. */
@Composable
private fun SungTimes(
    times: Int,
    writtenTimes: Int?,
    onTimesChanged: (Int?) -> Unit,
) = Column {
    SettingsSectionTitle(text = stringResource(Res.string.backing_section_times))
    SegmentedChoice(
        options = listOf(AUTOMATIC_TIMES to stringResource(Res.string.backing_section_times_automatic, times)) +
            passChoicesOf(writtenTimes ?: 1).map { count -> count to count.toString() },
        selected = writtenTimes ?: AUTOMATIC_TIMES,
        onSelected = { picked -> picked.takeUnless { it == AUTOMATIC_TIMES }.let { if (it != writtenTimes) onTimesChanged(it) } },
    )
}

/** The segment standing for no `times` written: a count is never 0. */
private const val AUTOMATIC_TIMES = 0
