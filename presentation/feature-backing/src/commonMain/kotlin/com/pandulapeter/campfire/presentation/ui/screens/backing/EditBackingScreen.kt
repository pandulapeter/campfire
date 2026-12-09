/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.back
import com.pandulapeter.campfire.presentation.resources.backing_groove_save_over
import com.pandulapeter.campfire.presentation.resources.edit_backing
import com.pandulapeter.campfire.presentation.resources.edit_backing_changed
import com.pandulapeter.campfire.presentation.resources.edit_backing_changed_title
import com.pandulapeter.campfire.presentation.resources.ic_back
import com.pandulapeter.campfire.presentation.resources.ic_save
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.SongBacking
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.appBar.CampfireTopAppBar
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.dialogs.ConfirmationDialog
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesContext
import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesPage
import com.pandulapeter.campfire.presentation.ui.sections.SectionKind
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindNames
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.painterResource
import com.pandulapeter.campfire.presentation.ui.workbench.BackingMenu
import com.pandulapeter.campfire.presentation.ui.workbench.BackingTempoPart
import com.pandulapeter.campfire.presentation.ui.workbench.BackingWorkbench
import com.pandulapeter.campfire.presentation.ui.workbench.ChartFromChordsSheet
import com.pandulapeter.campfire.presentation.ui.workbench.GrooveSavingHost
import com.pandulapeter.campfire.presentation.ui.workbench.rememberNewGroove

/**
 * Edit backing: the Backing screen's workbench ([BackingWorkbench]) on a song's whole file, under a bar of the song's
 * title, a back arrow (asking first about unsaved changes, `SongBacking.unsavedChangesQuestion`), and Save, enabled
 * while the working text differs from the song's. Its tempo is the song's override on this device, never written; its
 * menu holds Save as new… (the song's style kept as a library groove), New groove, and the Preferences. The working
 * text appears once it has been read, under Chart from chords where the song has chords but no grid.
 */
@Composable
fun EditBackingScreen(
    modifier: Modifier = Modifier,
    holders: EditBackingHolders,
    songFileName: String,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
) {
    val songBacking = holders.songBacking
    val verse = sectionKindNames()[SectionKind.VERSE]
    LaunchedEffect(songFileName) { songBacking.open(fileName = songFileName, sectionLabel = verse) }
    val edited by songBacking.edited.collectAsStateWithLifecycle()
    val isUnsaved by songBacking.isUnsaved.collectAsStateWithLifecycle()
    val isSaving by songBacking.isSaving.collectAsStateWithLifecycle()
    val songs by holders.libraryState.songsByFileName.collectAsStateWithLifecycle()
    ChangedOnDiskQuestion(songBacking)
    ChartFromChordsHost(songBacking = songBacking, userPreferences = holders.userPreferences)
    GrooveSavingHost(grooves = holders.backingGrooves)
    Column(modifier = modifier.fillMaxSize()) {
        EditBackingTopAppBar(
            title = songs[songFileName]?.title.orEmpty(),
            canSave = isUnsaved && !isSaving,
            onSave = { songBacking.save() },
            onBack = onBack,
        )
        val session = edited?.takeIf { it.fileName == songFileName }?.session
        AnimatedVisibility(visible = session != null, enter = fadeIn(), exit = fadeOut()) {
            if (session != null) {
                key(session) {
                    EditBackingWorkbench(holders = holders, session = session, contentPadding = contentPadding.only(start = true, end = true, bottom = true))
                }
            }
        }
    }
}

/** The workbench on the song's [session], its tempo this device's override of the song's and its menu without the groovebox's own saves. */
@Composable
private fun EditBackingWorkbench(
    holders: EditBackingHolders,
    session: BackingSession,
    contentPadding: PaddingValues,
) {
    val songBacking = holders.songBacking
    val tempo by songBacking.tempo.collectAsStateWithLifecycle()
    BackingWorkbench(
        session = session,
        grooves = holders.backingGrooves,
        controller = holders.metronomeController,
        userPreferences = holders.userPreferences,
        scrollState = rememberScrollState(),
        isSong = true,
        tempoPart = { reading, padding ->
            val effective = tempo
            BackingTempoPart(
                bpm = effective?.bpm ?: reading.tempo,
                isDefault = effective?.isDefault != false,
                onBpmChanged = { bpm -> songBacking.setTempo(MetronomePattern.coerceBpm(bpm)) },
                onReset = songBacking::resetTempo,
                contentPadding = padding,
            )
        },
        menu = {
            BackingMenu(
                onSave = null,
                isSaveEnabled = false,
                onSaveAsNew = { holders.backingGrooves.saveAsNew(from = session) },
                onSaveAsSong = null,
                onNewGroove = rememberNewGroove(session),
                onStartOver = null,
                onPreferencesClicked = { holders.dialogHost.showDialog(DialogType.Preferences(PreferencesContext.BACKING, PreferencesPage.BACKING)) },
            )
        },
        contentPadding = contentPadding,
    )
}

/** The song's title over "Edit backing", a back arrow, and Save (Ctrl / Cmd + S). */
@Composable
private fun EditBackingTopAppBar(
    title: String,
    canSave: Boolean,
    onSave: () -> Unit,
    onBack: () -> Unit,
) = CampfireTopAppBar(
    navigationIcon = {
        CampfireIconButton(
            icon = painterResource(Res.drawable.ic_back),
            label = stringResource(Res.string.back),
            onClick = onBack,
        )
    },
    title = {
        Column {
            Text(text = title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = stringResource(Res.string.edit_backing),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    },
    actions = {
        CampfireIconButton(
            icon = painterResource(Res.drawable.ic_save),
            label = stringResource(Res.string.save),
            shortcut = KeyShortcut.SAVE,
            enabled = canSave,
            onClick = onSave,
        )
    },
)

/** Chart from chords over Edit backing on a song with chords but no grid, while it waits on an answer. */
@Composable
private fun ChartFromChordsHost(
    songBacking: SongBacking,
    userPreferences: StateFlow<UserPreferences?>,
) {
    val sections by songBacking.chartFromChords.collectAsStateWithLifecycle()
    val preferences by userPreferences.collectAsStateWithLifecycle()
    ChartFromChordsSheet(
        sections = sections ?: return,
        notation = (preferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default).notation.toChordNotation(),
        onCreate = songBacking::createChart,
        onDismiss = songBacking::skipChart,
    )
}

/**
 * The question Save asks where the song's file changed since Edit backing read it: Save over it writes the whole working
 * text over the change, Cancel keeps editing.
 */
@Composable
private fun ChangedOnDiskQuestion(songBacking: SongBacking) {
    val isChangedOnDisk by songBacking.isChangedOnDisk.collectAsStateWithLifecycle()
    if (isChangedOnDisk) {
        ConfirmationDialog(
            title = stringResource(Res.string.edit_backing_changed_title),
            text = stringResource(Res.string.edit_backing_changed),
            confirmLabel = stringResource(Res.string.backing_groove_save_over),
            onDismiss = songBacking::keepEditing,
            onConfirm = songBacking::saveOverChangedFile,
        )
    }
}
