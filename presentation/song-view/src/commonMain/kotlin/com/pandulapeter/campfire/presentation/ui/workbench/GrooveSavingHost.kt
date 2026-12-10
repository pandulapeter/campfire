/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_groove_another_name
import com.pandulapeter.campfire.presentation.resources.backing_groove_changed
import com.pandulapeter.campfire.presentation.resources.backing_groove_changed_title
import com.pandulapeter.campfire.presentation.resources.backing_groove_name
import com.pandulapeter.campfire.presentation.resources.backing_groove_name_taken
import com.pandulapeter.campfire.presentation.resources.backing_groove_name_taken_title
import com.pandulapeter.campfire.presentation.resources.backing_groove_save_over
import com.pandulapeter.campfire.presentation.resources.backing_save_as_new
import com.pandulapeter.campfire.presentation.resources.backing_save_as_new_title
import com.pandulapeter.campfire.presentation.resources.backing_save_as_song_title
import com.pandulapeter.campfire.presentation.resources.create
import com.pandulapeter.campfire.presentation.resources.import_conflicts_replace
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.songs_new_song_title
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.GrooveSaving
import com.pandulapeter.campfire.presentation.ui.dialogs.ConfirmationDialog

/**
 * The question a save of the groove waits on ([BackingGrooves.saving]), each answered there: a name for Save as new… or
 * Save as song…; Replace, Another name, or Cancel where the library already has a groove of the name; and Save over it, Save as
 * new…, or Cancel where the groove's file changed since the draft took it, never written over unasked.
 */
@Composable
fun GrooveSavingHost(grooves: BackingGrooves) {
    val saving by grooves.saving.collectAsStateWithLifecycle()
    when (val question = saving) {
        null -> Unit
        is GrooveSaving.Naming -> key(question) {
            GrooveNameSheet(
                title = stringResource(if (question.isSong) Res.string.backing_save_as_song_title else Res.string.backing_save_as_new_title),
                label = stringResource(if (question.isSong) Res.string.songs_new_song_title else Res.string.backing_groove_name),
                name = question.name,
                confirmLabel = stringResource(if (question.isSong) Res.string.create else Res.string.save),
                // A name the library holds is asked about once given (NameTaken), not refused here.
                isNameFree = { true },
                // A song may be called None; a groove never is, as `none` names no groove.
                isNameReserved = { !question.isSong && ChordProBacking.isReservedName(it) },
                onNamed = grooves::named,
                onDismiss = { grooves.dismiss(question) },
            )
        }
        is GrooveSaving.NameTaken -> ConfirmationDialog(
            title = textResource(Res.string.backing_groove_name_taken_title, question.name),
            text = stringResource(Res.string.backing_groove_name_taken),
            confirmLabel = stringResource(Res.string.import_conflicts_replace),
            onDismiss = { grooves.dismiss(question) },
            onConfirm = grooves::replace,
            extraButton = {
                TextButton(onClick = grooves::renameTaken) { Text(stringResource(Res.string.backing_groove_another_name)) }
            },
        )
        is GrooveSaving.Changed -> ConfirmationDialog(
            title = stringResource(Res.string.backing_groove_changed_title),
            text = textResource(Res.string.backing_groove_changed, question.name),
            confirmLabel = stringResource(Res.string.backing_groove_save_over),
            onDismiss = { grooves.dismiss(question) },
            onConfirm = grooves::overwrite,
            extraButton = {
                TextButton(onClick = grooves::saveAsNew) { Text(stringResource(Res.string.backing_save_as_new)) }
            },
        )
    }
}
