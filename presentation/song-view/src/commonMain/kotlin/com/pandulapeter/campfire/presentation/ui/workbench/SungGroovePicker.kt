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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_grids_groove
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.groovePicker.GroovePickerSheet

/**
 * The groove picker of the lyric section whose `{x_campfire_over}` is [ordinal], playing [groove] (its own groove
 * line's, null for its grid's): its grid's groove first, the default, then every groove of its grid's meter
 * ([timeSignature]), a copy of the one picked written for it alone ([BackingSession.pickForSung]), as a grid's section picks one ([SectionGroovePicker]).
 */
@Composable
internal fun SungGroovePicker(
    ordinal: Int,
    groove: String?,
    timeSignature: TimeSignature,
    reading: BackingDraftReading,
    grooves: BackingGrooves,
    session: BackingSession,
    onDismiss: () -> Unit,
) {
    val choices by grooves.choices.collectAsStateWithLifecycle()
    GroovePickerSheet(
        choices = choices,
        style = groove?.let { name -> reading.grooves.firstOrNull { it.name == name } },
        origin = session.draft.originOf(groove),
        timeSignature = timeSignature,
        normalizeForSearch = grooves.normalizeForSearch,
        onPicked = { choice, tab -> session.pickForSung(ordinal, choice, tab) },
        onNewGroove = null,
        libraryGrooves = grooves,
        isSongsGroovePicked = groove == null,
        onSongsGroovePicked = { session.pickForSung(ordinal, choice = null, tab = null) },
        defaultGrooveTitle = stringResource(Res.string.backing_grids_groove),
        onDismiss = onDismiss,
    )
}
