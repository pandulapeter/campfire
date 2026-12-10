/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.groovePicker

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_new_groove
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove
import com.pandulapeter.campfire.presentation.resources.backing_style
import com.pandulapeter.campfire.presentation.resources.backing_style_built_in
import com.pandulapeter.campfire.presentation.resources.backing_style_from_songs
import com.pandulapeter.campfire.presentation.resources.backing_style_none_for_meter
import com.pandulapeter.campfire.presentation.resources.backing_style_songs_empty
import com.pandulapeter.campfire.presentation.resources.backing_style_songs_none_for_meter
import com.pandulapeter.campfire.presentation.resources.field_problem_needs_newer_version
import com.pandulapeter.campfire.presentation.resources.backing_style_yours
import com.pandulapeter.campfire.presentation.resources.backing_style_yours_empty
import com.pandulapeter.campfire.presentation.resources.backing_style_yours_none_for_meter
import com.pandulapeter.campfire.presentation.resources.edit_backing
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.ic_backing
import com.pandulapeter.campfire.presentation.ui.backing.GrooveChoice
import com.pandulapeter.campfire.presentation.ui.backing.GrooveChoices
import com.pandulapeter.campfire.presentation.ui.backing.GroovePickerTab
import com.pandulapeter.campfire.presentation.ui.backing.fits
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.RadioListItem
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.components.fadingVerticalEdges
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.components.list.LIST_ITEM_KEYLINE
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.SheetFooterFrame
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import org.jetbrains.compose.resources.painterResource

/**
 * The style pill's sheet: the grooves of the grid's meter in three tabs, the built-ins, the library's own (Yours), and
 * the styles the library's songs define (From songs), each saying so in a line where none is of the meter. The tabs are
 * pinned at the sheet's bottom, as the Preferences' page buttons are ([SheetFooterFrame]), the list scrolling above them.
 * A groove picked is a copy loaded onto the draft, and closes the sheet. The sheet opens on the tab of the groove the
 * draft came from; a groove is marked only while the draft plays it as picked from there, unchanged
 * ([GrooveChoice.isPlayed]). New groove, in the header across from the close button, is there whichever tab is open.
 * A section's picker has none, and leads every tab with the song's groove instead ([onSongsGroovePicked]; a lyric
 * section's, with its grid's, named by [defaultGrooveTitle]). Opened on a
 * song's screen, the header offers Edit backing there ([onEditBacking]): the whole groove editor, which the song's
 * screen does not hold.
 *
 * @param choices Null until the built-ins are read, so that a line saying none fits never flashes in a meter that has some.
 */
@Composable
fun GroovePickerSheet(
    choices: GrooveChoices?,
    style: BackingStyle?,
    origin: GrooveOrigin?,
    timeSignature: TimeSignature,
    onPicked: (GrooveChoice, GroovePickerTab) -> Unit,
    onNewGroove: (() -> Unit)?,
    isSongsGroovePicked: Boolean = false,
    onSongsGroovePicked: (() -> Unit)? = null,
    defaultGrooveTitle: String? = null,
    onEditBacking: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) = CampfireBottomSheet(
    title = stringResource(Res.string.backing_style),
    actions = if (onNewGroove == null && onEditBacking == null) {
        null
    } else {
        { close ->
            onEditBacking?.let { editBacking ->
                CampfireIconButton(
                    icon = painterResource(Res.drawable.ic_backing),
                    label = stringResource(Res.string.edit_backing),
                    onClick = {
                        close()
                        editBacking()
                    },
                )
            }
            onNewGroove?.let { newGroove ->
                CampfireIconButton(
                    icon = painterResource(Res.drawable.ic_add),
                    label = stringResource(Res.string.backing_new_groove),
                    onClick = {
                        newGroove()
                        close()
                    },
                )
            }
        }
    },
    onDismiss = onDismiss,
) { contentPadding ->
    CountAsOverlay()
    var tab by remember { mutableStateOf(openingTabOf(choices, style, origin)) }
    val sheet = this
    SheetFooterFrame(
        modifier = Modifier.weight(1f, fill = false),
        isFooterShown = true,
        footer = {
            SegmentedChoice(
                modifier = Modifier.padding(contentPadding.only(bottom = true)).padding(top = 8.dp),
                options = listOf(
                    GroovePickerTab.BUILT_IN to stringResource(Res.string.backing_style_built_in),
                    GroovePickerTab.YOURS to stringResource(Res.string.backing_style_yours),
                    GroovePickerTab.FROM_SONGS to stringResource(Res.string.backing_style_from_songs),
                ),
                selected = tab,
                onSelected = { tab = it },
            )
        },
    ) {
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fadingVerticalEdges(scrollState, sheetContainerColor())
                .bounceVerticalScroll(scrollState)
                .padding(bottom = 8.dp),
        ) {
            if (onSongsGroovePicked != null) {
                RadioListItem(
                    title = defaultGrooveTitle ?: stringResource(Res.string.backing_songs_groove),
                    isSelected = isSongsGroovePicked,
                    onSelected = {
                        onSongsGroovePicked()
                        sheet.close()
                    },
                )
            }
            if (choices != null) {
                val all = when (tab) {
                    GroovePickerTab.BUILT_IN -> choices.builtIns
                    GroovePickerTab.YOURS -> choices.yours
                    GroovePickerTab.FROM_SONGS -> choices.fromSongs
                }
                val fitting = all.filter { it.style.fits(timeSignature) }
                if (fitting.isEmpty()) {
                    GroovePickerLine(text = emptyLineOf(tab = tab, isEmpty = all.isEmpty(), timeSignature = timeSignature))
                }
                fitting.forEach { choice ->
                    RadioListItem(
                        title = choice.style.name,
                        // A groove this version cannot play says so in place of what tells it apart.
                        description = if (choice.style.needsNewerVersion) stringResource(Res.string.field_problem_needs_newer_version) else choice.description,
                        isSelected = choice.isPlayed(style, origin),
                        onSelected = {
                            onPicked(choice, tab)
                            sheet.close()
                        },
                    )
                }
            }
        }
    }
}

/** The line a tab shows in place of its list: that it holds nothing yet, or nothing of the grid's meter. */
@Composable
private fun emptyLineOf(tab: GroovePickerTab, isEmpty: Boolean, timeSignature: TimeSignature) = when (tab) {
    GroovePickerTab.BUILT_IN -> stringResource(Res.string.backing_style_none_for_meter, timeSignature.toString())
    GroovePickerTab.YOURS -> if (isEmpty) {
        stringResource(Res.string.backing_style_yours_empty)
    } else {
        stringResource(Res.string.backing_style_yours_none_for_meter, timeSignature.toString())
    }
    GroovePickerTab.FROM_SONGS -> if (isEmpty) {
        stringResource(Res.string.backing_style_songs_empty)
    } else {
        stringResource(Res.string.backing_style_songs_none_for_meter, timeSignature.toString())
    }
}

@Composable
private fun GroovePickerLine(text: String) = Text(
    modifier = Modifier.fillMaxWidth().padding(horizontal = LIST_ITEM_KEYLINE, vertical = 8.dp),
    text = text,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** The tab of the groove the draft came from: a library groove's Yours, a song's style From songs, else Built-in. */
private fun openingTabOf(choices: GrooveChoices?, style: BackingStyle?, origin: GrooveOrigin?) = when {
    origin is GrooveOrigin.Library -> GroovePickerTab.YOURS
    origin == null && choices?.fromSongs?.any { it.isPlayed(style, null) } == true -> GroovePickerTab.FROM_SONGS
    else -> GroovePickerTab.BUILT_IN
}
