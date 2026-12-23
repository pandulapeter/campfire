/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import com.pandulapeter.campfire.chordpro.edit.ChordProExtra
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType

/** What the export of [dialog] leaves out: nothing until it is chosen, kept through a rotation, and gone with the dialog. */
@Composable
internal fun rememberLeftOutExtras(dialog: DialogType): MutableState<Set<ChordProExtra>> =
    rememberSaveable(dialog, stateSaver = EXTRAS_SAVER) { mutableStateOf(emptySet()) }

private val EXTRAS_SAVER = listSaver<Set<ChordProExtra>, String>(
    save = { extras -> extras.map { it.name } },
    restore = { names -> ChordProExtra.entries.filterTo(mutableSetOf()) { it.name in names } },
)
