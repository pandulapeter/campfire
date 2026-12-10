/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_groove
import com.pandulapeter.campfire.presentation.resources.backing_groove_automatic
import com.pandulapeter.campfire.presentation.resources.backing_new_groove
import com.pandulapeter.campfire.presentation.resources.backing_grids_groove
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove
import com.pandulapeter.campfire.presentation.resources.edit_groove
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.ic_edit
import com.pandulapeter.campfire.presentation.ui.backing.SongSectionGrooves
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.CampfireListItem
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.fadingVerticalEdges
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.DIALOG_CHECKLIST_ROW_INSET
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import org.jetbrains.compose.resources.painterResource

/**
 * The sheet a section's groove chip opens ([SongBackingControls.pick]): this song's grooves, since the song's file is
 * where they live. The song's groove first (a lyric section's, its grid's), which takes the section's own away, then the
 * file's other grooves of the section's meter by name ([songGrooveRowsOf]), the one the section plays marked; one picked
 * is named on the section, written at once ([SongSectionGrooves]), nothing copied. Each row's Edit groove opens the
 * groove sheet on it (a lyric section's first row, Grid's groove, the grid's), and New groove, always last, the
 * start-from picker ([SongBackingControls.startFrom]); both wait, disabled, for the built-ins, which the groove sheet reads
 * the song with. The song is named under the title ([subtitle]).
 */
@Composable
internal fun SongGroovesHost(controls: SongBackingControls?, sectionGrooves: SongSectionGrooves, subtitle: String) {
    val pick = controls?.pick ?: return
    val builtIns by controls.builtIns.collectAsStateWithLifecycle()
    val automatic = stringResource(Res.string.backing_groove_automatic)
    val rows = remember(pick, builtIns, automatic) { songGrooveRowsOf(pick, builtIns.orEmpty(), automatic) }
    val isRead = builtIns != null
    LaunchedEffect(pick) { println("Song grooves sheet opened: ${if (pick.place is BackingPlace.Sung) "lyric section" else "grid"}") }
    // Each choice closes the sheet, which clears its own pick once it has slid away, as for any other way it closes.
    CampfireBottomSheet(title = stringResource(Res.string.backing_groove), subtitle = subtitle, onDismiss = { controls.pick = null }) { contentPadding ->
        CountAsOverlay()
        val sheet = this
        fun edit(groove: String?) = { controls.openGrooveSheet(SongGrooveOpening(pick, groove, start = null)).also { sheet.close() } }
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .fadingVerticalEdges(scrollState, sheetContainerColor())
                .bounceVerticalScroll(scrollState)
                .padding(contentPadding.only(bottom = true))
                .padding(vertical = 8.dp),
        ) {
            SongGrooveRow(
                title = stringResource(if (pick.place is BackingPlace.Sung) Res.string.backing_grids_groove else Res.string.backing_songs_groove),
                description = rows.defaultDescription,
                isSelected = rows.isDefaultPlayed,
                onPicked = {
                    pick.picked(sectionGrooves, groove = null)
                    sheet.close()
                },
                onEdit = rows.defaultEdited?.let(::edit),
                isEditable = isRead,
            )
            rows.grooves.forEach { groove ->
                SongGrooveRow(
                    title = groove.title,
                    description = null,
                    isSelected = groove.name == rows.played,
                    onPicked = {
                        pick.picked(sectionGrooves, groove = groove.name)
                        sheet.close()
                    },
                    onEdit = edit(groove.title),
                    isEditable = isRead,
                )
            }
            ActionListItem(
                modifier = Modifier.padding(horizontal = DIALOG_CHECKLIST_ROW_INSET),
                title = stringResource(Res.string.backing_new_groove),
                icon = painterResource(Res.drawable.ic_add),
                isEnabled = isRead,
                onClick = {
                    controls.startFrom = pick
                    sheet.close()
                },
            )
        }
    }
}

/**
 * A groove of the song: a radio row picking it for the section, with an Edit groove button where it can be edited,
 * disabled until it can be opened ([isEditable]) rather than popping in.
 */
@Composable
private fun SongGrooveRow(
    title: String,
    description: String?,
    isSelected: Boolean,
    onPicked: () -> Unit,
    onEdit: (() -> Unit)?,
    isEditable: Boolean,
) = CampfireListItem(
    modifier = Modifier.padding(horizontal = DIALOG_CHECKLIST_ROW_INSET),
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    headlineContent = { Text(text = title, style = nameStyle(title)) },
    supportingContent = description?.let { { Text(text = it, style = nameStyle(it)) } },
    leadingContent = { RadioButton(selected = isSelected, onClick = null) },
    trailingContent = onEdit?.let { edit ->
        {
            CampfireIconButton(
                icon = painterResource(Res.drawable.ic_edit),
                label = stringResource(Res.string.edit_groove),
                enabled = isEditable,
                onClick = edit,
            )
        }
    },
    isSelected = isSelected,
    onClick = onPicked,
)

/** Names [groove] (null for the song's, or a lyric section's grid's) as the groove of the place picked for. */
private fun SongGroovePick.picked(sectionGrooves: SongSectionGrooves, groove: String?) = when (place) {
    is BackingPlace.Grids -> sectionGrooves.pick(fileName, place.environments, groove)
    is BackingPlace.Sung -> sectionGrooves.pickSung(fileName, place.ordinal, groove)
}
