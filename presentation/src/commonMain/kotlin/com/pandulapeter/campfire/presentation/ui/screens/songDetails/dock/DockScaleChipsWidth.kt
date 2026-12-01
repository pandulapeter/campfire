/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_scales_other
import com.pandulapeter.campfire.presentation.resources.song_details_scales_unheld
import com.pandulapeter.campfire.presentation.ui.components.controls.SELECTABLE_CHIP_PADDING
import com.pandulapeter.campfire.presentation.ui.scales.scaleTitle
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection

/**
 * How wide the song's scale chips are in one line ([DockScaleChips], gaps included, the row's padding not), measured as
 * text from the scales its page handed up in [content], before anything is laid out: null where it has none to show
 * (the scale suggestions off, no group). The dock weighs it against the room between its controls
 * (`scalesFitBesideControls`).
 */
@Composable
internal fun dockScaleChipsWidth(content: DockContent?): Dp? {
    val suggestions = content?.scaleSuggestions ?: return null
    val groups = content.model.scaleGroups
    if (groups.isEmpty()) return null
    val other = stringResource(Res.string.song_details_scales_other)
    val unheld = stringResource(Res.string.song_details_scales_unheld)
    val typography = MaterialTheme.typography
    val items = mutableListOf<DockScaleRowItem>()
    // The order the dock draws its rows in changes nothing of their sum, so the section's own order is measured.
    RenderSection.Scales(groups).rows.forEach { row ->
        dockScaleRowTitle(row = row, groups = groups, other = other)?.let { items += DockScaleRowItem(it, typography.titleSmall, isChip = false) }
        val scales = row.scalesOf(groups)
        if (scales.isEmpty()) items += DockScaleRowItem(unheld, typography.bodyMedium, isChip = false)
        scales.forEach { scale ->
            items += DockScaleRowItem(scaleTitle(scale, row.rootNameOf(groups), suggestions.notation), typography.labelLarge, isChip = true)
        }
    }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(items, measurer, density) {
        with(density) {
            // Each part rounded to pixels as a layout rounds it, so that the sum stays within a pixel of the laid-out row.
            val chipPadding = SELECTABLE_CHIP_PADDING.roundToPx() * 2
            val widths = items.map { item ->
                measurer.measure(text = item.text, style = item.style, softWrap = false).size.width + if (item.isChip) chipPadding else 0
            }
            dockScaleRowWidthPx(widths, gap = DOCK_ITEM_GAP.roundToPx()).toDp()
        }
    }
}

/** The one-line width, in pixels, of items [widths] wide each, [gap] apart. */
internal fun dockScaleRowWidthPx(widths: List<Int>, gap: Int) = if (widths.isEmpty()) 0 else widths.sum() + gap * (widths.size - 1)

/**
 * Whether the dock's scale row waits for the song's page to hand up its scales: the row is on ([hasScaleRow]) but the
 * page's content, there already ([hasContent]), was drawn without scale suggestions ([hasPageScales] false), which is a
 * switch that brings them (Scale suggestions, the Chords, or the Scales feature) just turned on and the page still
 * showing its frame from before, its model not yet built with them (`rememberStagedSongFrame`). Never on a screen's
 * first frame (no content), which has nothing to hold.
 */
internal fun isWaitingForScales(hasScaleRow: Boolean, hasContent: Boolean, hasPageScales: Boolean) = hasScaleRow && hasContent && !hasPageScales

/**
 * Whether the scale chips' width ([isMeasured]: measured from the page's scales this composition) is data arriving: the
 * first one this screen measured for the song ([wasMeasuredForSong] false) while the song stayed the same ([isSameSong]),
 * correcting the guess the song left last time or none, unless the dock was waiting for those scales after a switch
 * ([wasWaitingForScales]), whose change is the reader's and is staged.
 */
internal fun isScalesWidthArriving(isMeasured: Boolean, isSameSong: Boolean, wasMeasuredForSong: Boolean, wasWaitingForScales: Boolean) =
    isMeasured && isSameSong && !wasMeasuredForSong && !wasWaitingForScales

/** A title, a note, or a chip of the dock's line of scale chips, as [dockScaleChipsWidth] measures it. */
private data class DockScaleRowItem(val text: String, val style: TextStyle, val isChip: Boolean)
