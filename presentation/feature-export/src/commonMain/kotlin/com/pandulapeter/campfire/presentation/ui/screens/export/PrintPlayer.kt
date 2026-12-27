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
import com.pandulapeter.campfire.data.model.preferences.ChordNames
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType

/**
 * The player a PDF is for, as far as they are not the reader: what was picked on the export screen, null and empty where
 * nothing was, which is the app's own setting. Chosen for this opening alone and never stored: a sheet made for a
 * ukulele once would otherwise go on being one, found out about on paper.
 *
 * @param tunings The tuning picked for each instrument picked, by id as in [UserPreferences.tunings], a standard one too,
 *   since the reader's own may be another.
 */
internal data class PrintPlayer(
    val instrument: UserPreferences.Instrument? = null,
    val tunings: Map<String, String> = emptyMap(),
    val notation: UserPreferences.Notation? = null,
    val accidentals: UserPreferences.Accidentals? = null,
    val chordNames: ChordNames? = null,
)

/** The preferences [player] reads their sheets by: these, with what was picked for them. */
internal fun UserPreferences.of(player: PrintPlayer) = copy(
    instrument = player.instrument ?: instrument,
    tunings = tunings + player.tunings,
    chordSpelling = chordSpelling.copy(notation = player.notation ?: chordSpelling.notation, accidentals = player.accidentals ?: chordSpelling.accidentals),
    chordNames = player.chordNames ?: chordNames,
)

/** The player the PDF of [dialog] is for: the reader until another is picked, kept through a rotation, and gone with the dialog. */
@Composable
internal fun rememberPrintPlayer(dialog: DialogType): MutableState<PrintPlayer> =
    rememberSaveable(dialog, stateSaver = PLAYER_SAVER) { mutableStateOf(PrintPlayer()) }

/** The picks by name, an empty one for none, then the tunings as an instrument and a tuning each. */
internal val PLAYER_SAVER = listSaver<PrintPlayer, String>(
    save = { player ->
        listOf(player.instrument, player.notation, player.accidentals, player.chordNames).map { it?.name.orEmpty() } + player.tunings.flatMap { listOf(it.key, it.value) }
    },
    restore = { saved ->
        PrintPlayer(
            instrument = UserPreferences.Instrument.entries.firstOrNull { it.name == saved[0] },
            notation = UserPreferences.Notation.entries.firstOrNull { it.name == saved[1] },
            accidentals = UserPreferences.Accidentals.entries.firstOrNull { it.name == saved[2] },
            chordNames = ChordNames.entries.firstOrNull { it.name == saved[3] },
            tunings = saved.drop(4).chunked(2).associate { (instrument, tuning) -> instrument to tuning },
        )
    },
)
