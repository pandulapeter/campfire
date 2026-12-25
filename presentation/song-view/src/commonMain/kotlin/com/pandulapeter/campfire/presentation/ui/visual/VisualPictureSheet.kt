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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_image
import com.pandulapeter.campfire.presentation.resources.ic_import
import com.pandulapeter.campfire.presentation.resources.ic_move_down
import com.pandulapeter.campfire.presentation.resources.ic_move_up
import com.pandulapeter.campfire.presentation.resources.setlists_move_down
import com.pandulapeter.campfire.presentation.resources.setlists_move_up
import com.pandulapeter.campfire.presentation.resources.song_image
import com.pandulapeter.campfire.presentation.resources.song_image_download
import com.pandulapeter.campfire.presentation.resources.visual_picture_alignment
import com.pandulapeter.campfire.presentation.resources.visual_picture_automatic
import com.pandulapeter.campfire.presentation.resources.visual_picture_center
import com.pandulapeter.campfire.presentation.resources.visual_picture_large
import com.pandulapeter.campfire.presentation.resources.visual_picture_left
import com.pandulapeter.campfire.presentation.resources.visual_picture_medium
import com.pandulapeter.campfire.presentation.resources.visual_picture_replace
import com.pandulapeter.campfire.presentation.resources.visual_picture_right
import com.pandulapeter.campfire.presentation.resources.visual_picture_size
import com.pandulapeter.campfire.presentation.resources.visual_picture_small
import com.pandulapeter.campfire.presentation.ui.chart.SectionAction
import com.pandulapeter.campfire.presentation.ui.chart.SheetRemoveButton
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.components.menu.PictureSourceMenu
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.platform.PictureSource
import org.jetbrains.compose.resources.StringResource

/**
 * What a picture of the song (an `{image}` line) opens on the Visual pane, nothing to save, every press written at once:
 * the picture as the song draws it ([drawn], where the editor draws one), Replace (the picture menu, [onReplaced], where
 * the editor picks pictures), Download where it names one by its address and is not kept yet ([onDownload]), Move up and
 * Move down ([onMoved], the sheet staying on it, disabled where it has nowhere to go), its size ([size] marked, none for one written by hand, [onSized]) and
 * its alignment ([alignment], [onAligned]) as chips, and Remove in the header. Replace and Download hand the picture to
 * the editor, which writes it once kept, so the sheet closes with them.
 */
@Composable
internal fun VisualPictureSheet(
    drawn: (@Composable () -> Unit)?,
    replace: PictureReplacement?,
    onDownload: (() -> Unit)?,
    onMoved: (isUp: Boolean) -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    size: PictureSize?,
    onSized: (PictureSize) -> Unit,
    alignment: PictureAlignment,
    onAligned: (PictureAlignment) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) = CampfireBottomSheet(
    title = stringResource(Res.string.song_image),
    titleMaxLines = 2,
    actions = { close -> SheetRemoveButton(onRemove = onRemove, close = close) },
    onDismiss = onDismiss,
) { contentPadding ->
    CountAsOverlay()
    val sheet = this
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
            .fadingTopEdge(scrollState, sheetContainerColor())
            .bounceVerticalScroll(scrollState)
            .padding(contentPadding)
            .padding(bottom = 16.dp),
    ) {
        drawn?.invoke()
        PictureActions(
            replace = replace?.let { PictureReplacement(it.canPickPhotos, onPick = { source -> it.onPick(source).also { sheet.close() } }, onLink = { it.onLink().also { sheet.close() } }) },
            onDownload = onDownload?.let { { it().also { sheet.close() } } },
            onMoved = onMoved,
            canMoveUp = canMoveUp,
            canMoveDown = canMoveDown,
        )
        PictureChips(title = Res.string.visual_picture_size, entries = PictureSize.entries, selected = size, nameOf = ::sizeName, onSelected = onSized)
        PictureChips(title = Res.string.visual_picture_alignment, entries = PictureAlignment.entries, selected = alignment, nameOf = ::alignmentName, onSelected = onAligned)
    }
}

/** Replace on a picture's sheet: the picture menu's sources ([onPick], photos where [canPickPhotos]) and an address ([onLink]). */
internal class PictureReplacement(
    val canPickPhotos: Boolean,
    val onPick: (PictureSource) -> Unit,
    val onLink: () -> Unit,
)

/** Replace, Download, Move up, and Move down, as the pills of a part's sheet. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PictureActions(
    replace: PictureReplacement?,
    onDownload: (() -> Unit)?,
    onMoved: (isUp: Boolean) -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
) = FlowRow(
    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 24.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    if (replace != null) {
        PictureSourceMenu(
            isMultiple = false,
            hasPhotos = replace.canPickPhotos,
            button = { open -> SectionAction(icon = Res.drawable.ic_image, label = Res.string.visual_picture_replace, onClick = open) },
            onPick = replace.onPick,
            onLink = replace.onLink,
        )
    }
    if (onDownload != null) SectionAction(icon = Res.drawable.ic_import, label = Res.string.song_image_download, onClick = onDownload)
    SectionAction(icon = Res.drawable.ic_move_up, label = Res.string.setlists_move_up, isEnabled = canMoveUp, onClick = { onMoved(true) })
    SectionAction(icon = Res.drawable.ic_move_down, label = Res.string.setlists_move_down, isEnabled = canMoveDown, onClick = { onMoved(false) })
}

/** A row of chips named [title], one radio group of [entries], [selected] marked, as a note's looks are. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> PictureChips(title: StringResource, entries: List<T>, selected: T?, nameOf: (T) -> StringResource, onSelected: (T) -> Unit) =
    Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 24.dp)) {
        Text(text = stringResource(title), style = MaterialTheme.typography.titleSmall)
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            entries.forEach { entry ->
                SelectableChip(
                    isSelected = entry == selected,
                    role = Role.RadioButton,
                    onClick = { if (entry != selected) onSelected(entry) },
                ) { contentColor ->
                    Text(text = stringResource(nameOf(entry)), style = MaterialTheme.typography.labelLarge, color = contentColor)
                }
            }
        }
    }

private fun sizeName(size: PictureSize) = when (size) {
    PictureSize.AUTOMATIC -> Res.string.visual_picture_automatic
    PictureSize.SMALL -> Res.string.visual_picture_small
    PictureSize.MEDIUM -> Res.string.visual_picture_medium
    PictureSize.LARGE -> Res.string.visual_picture_large
}

private fun alignmentName(alignment: PictureAlignment) = when (alignment) {
    PictureAlignment.LEFT -> Res.string.visual_picture_left
    PictureAlignment.CENTER -> Res.string.visual_picture_center
    PictureAlignment.RIGHT -> Res.string.visual_picture_right
}
