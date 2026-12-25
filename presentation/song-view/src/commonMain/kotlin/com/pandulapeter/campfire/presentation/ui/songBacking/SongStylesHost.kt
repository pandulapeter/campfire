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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.grid.ChordProTunes
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_bars_style
import com.pandulapeter.campfire.presentation.resources.backing_style
import com.pandulapeter.campfire.presentation.resources.backing_style_automatic
import com.pandulapeter.campfire.presentation.resources.backing_style_for_part
import com.pandulapeter.campfire.presentation.resources.backing_new_style
import com.pandulapeter.campfire.presentation.resources.style_default
import com.pandulapeter.campfire.presentation.resources.style_default_automatic_instead
import com.pandulapeter.campfire.presentation.resources.edit_style
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.ic_edit
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.CampfireListItem
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.fadingVerticalEdges
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.components.shrinkToFit
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.DIALOG_CHECKLIST_ROW_INSET
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import org.jetbrains.compose.resources.painterResource

/**
 * The sheet a section's style chip opens ([SongBackingControls.pick]): this song's styles, since the song's file is
 * where they live. The song's style first (a lyric section's, its grid's), which takes the section's own away, then the
 * file's other styles of the section's meter by name ([songStyleRowsOf]), the one the section plays marked; one picked
 * is named on the section, written at once ([SongStyleWrites.pick]), nothing copied. Each row's Edit style opens the
 * style sheet on it (a lyric section's first row, Grid's style, the grid's), and New style, always last, the
 * start-from picker ([SongBackingControls.startFrom]); the song's row offers Choose too, beside
 * its Edit ([SongsStyleChoice]: another style the song holds made its own, [SongStyleWrites.pickSongs]).
 * All wait, disabled, for the built-ins, which the style sheet reads the song with. The title names the part
 * by its label in the text ([sectionLabelOf]: "Style for Verse 1"). A tab's lists the song's style first, as a grid's does,
 * and its header says whether the song plays it at its place ([TabPlayedChoice],
 * [SongStyleWrites.playTabs]); a tune's names what plays its melody ([TuneInstrumentChoice], [SongStyleWrites.playTuneOn]).
 */
@Composable
fun SongStylesHost(controls: SongBackingControls?, writes: SongStyleWrites) {
    val pick = controls?.pick ?: return
    val builtIns by controls.builtIns.collectAsStateWithLifecycle()
    val automatic = stringResource(Res.string.backing_style_automatic)
    val rows = remember(pick, builtIns, automatic) { songStyleRowsOf(pick, builtIns.orEmpty(), automatic) }
    val isRead = builtIns != null
    val partName = remember(pick) { sectionLabelOf(pick) }
    val title = partName?.let { textResource(Res.string.backing_style_for_part, it) } ?: stringResource(Res.string.backing_style)
    LaunchedEffect(pick) {
        val kind = when (pick.place) {
            is BackingPlace.Sung -> "lyric section"
            is BackingPlace.Tabs -> "tab"
            is BackingPlace.Grids -> "grid"
            is BackingPlace.Tune -> "tune"
        }
        println("Song styles sheet opened: $kind")
    }
    // Each choice closes the sheet, which clears its own pick once it has slid away, as for any other way it closes.
    CampfireBottomSheet(
        title = title,
        actions = when (val place = pick.place) {
            is BackingPlace.Tabs -> { close ->
                TabPlayedChoice(
                    isPlayed = pick.isTabPlayed,
                    onPicked = { isPlayed ->
                        writes.playTabs(pick.fileName, place.environments, isPlayed)
                        close()
                    },
                )
            }

            is BackingPlace.Tune -> pick.tune?.let { tune ->
                { close ->
                    TuneInstrumentChoice(
                        selected = remember(pick) { ChordProTunes.instrumentsOf(pick.text).getOrNull(tune) } ?: ChordProTunes.DEFAULT_INSTRUMENT,
                        onPicked = { instrument ->
                            writes.playTuneOn(pick.fileName, tune, instrument)
                            close()
                        },
                    )
                }
            }

            is BackingPlace.Grids, is BackingPlace.Sung -> null
        },
        onDismiss = { controls.pick = null },
    ) { contentPadding ->
        CountAsOverlay()
        val sheet = this
        fun edit(styleName: String?) = { controls.openStyleSheet(SongStyleOpening(pick, styleName, start = null)).also { sheet.close() } }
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
            SongStyleRow(
                title = stringResource(
                    when (pick.place) {
                        is BackingPlace.Sung -> Res.string.backing_bars_style
                        is BackingPlace.Grids, is BackingPlace.Tabs, is BackingPlace.Tune -> Res.string.style_default
                    },
                ),
                description = rows.unfitDefault?.let { textResource(Res.string.style_default_automatic_instead, it, pick.timeSignature.toString()) } ?: rows.defaultDescription,
                isSelected = rows.isDefaultPlayed,
                onPicked = {
                    writes.pick(pick, styleName = null)
                    sheet.close()
                },
                onEdit = rows.defaultEdited?.let(::edit),
                isEditable = isRead,
                // The song takes another of its styles as its own here, the one it had kept in its file.
                choice = rows.songChoices.takeIf { it.isNotEmpty() }?.let { choices ->
                    {
                        SongsStyleChoice(
                            choices = choices,
                            isEnabled = isRead,
                            onPicked = { styleName ->
                                writes.pickSongs(pick.fileName, styleName)
                                sheet.close()
                            },
                        )
                    }
                },
            )
            rows.styles.forEach { row ->
                SongStyleRow(
                    title = row.title,
                    description = null,
                    isSelected = row.name == rows.played,
                    onPicked = {
                        writes.pick(pick, styleName = row.name)
                        sheet.close()
                    },
                    onEdit = edit(row.title),
                    isEditable = isRead,
                )
            }
            ActionListItem(
                modifier = Modifier.padding(horizontal = DIALOG_CHECKLIST_ROW_INSET),
                title = stringResource(Res.string.backing_new_style),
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
 * A style of the song: a radio row picking it for the section, with an Edit style button where it can be edited,
 * disabled until it can be opened ([isEditable]) rather than popping in, after the [choice] where there is one.
 */
@Composable
private fun SongStyleRow(
    title: String,
    description: String?,
    isSelected: Boolean,
    onPicked: () -> Unit,
    onEdit: (() -> Unit)?,
    isEditable: Boolean,
    choice: (@Composable () -> Unit)? = null,
) = CampfireListItem(
    modifier = Modifier.padding(horizontal = DIALOG_CHECKLIST_ROW_INSET),
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    headlineContent = {
        // Smaller, as the line under it, where [choice] leaves a word too little room, never broken between two letters.
        Text(text = title, style = nameStyle(title), autoSize = LocalTextStyle.current.fontSize.shrinkToFit(wrapsFirst = true))
    },
    supportingContent = description?.let { { Text(text = it, style = nameStyle(it), autoSize = LocalTextStyle.current.fontSize.shrinkToFit(wrapsFirst = true)) } },
    leadingContent = { RadioButton(selected = isSelected, onClick = null) },
    trailingContent = if (onEdit == null && choice == null) {
        null
    } else {
        {
            Row(verticalAlignment = Alignment.CenterVertically) {
                choice?.invoke()
                if (onEdit != null) {
                    CampfireIconButton(
                        icon = painterResource(Res.drawable.ic_edit),
                        label = stringResource(Res.string.edit_style),
                        enabled = isEditable,
                        onClick = onEdit,
                    )
                }
            }
        }
    },
    isSelected = isSelected,
    onClick = onPicked,
)
