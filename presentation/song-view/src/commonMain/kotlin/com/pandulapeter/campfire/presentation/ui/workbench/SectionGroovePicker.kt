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
import com.pandulapeter.campfire.chordpro.grid.GridSection
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.groovePicker.GroovePickerSheet

/**
 * The groove picker of a [section] (its sheet's Groove pill): the song's groove first, the default, which takes the
 * section's own groove away, then every groove of its meter, a copy of the one picked written for the section alone
 * ([BackingSession.pickForSection]). No New groove: a section starts one from the groove part, once it plays another.
 */
@Composable
internal fun SectionGroovePicker(
    section: GridSection,
    reading: BackingDraftReading,
    grooves: BackingGrooves,
    session: BackingSession,
    onDismiss: () -> Unit,
) {
    val choices by grooves.choices.collectAsStateWithLifecycle()
    val groove = section.groove?.takeUnless { it == reading.style?.name }
    GroovePickerSheet(
        choices = choices,
        style = groove?.let { name -> reading.grooves.firstOrNull { it.name == name } },
        origin = session.draft.originOf(groove),
        timeSignature = reading.timeSignatureOf(section.environment),
        normalizeForSearch = grooves.normalizeForSearch,
        onPicked = { choice, tab -> session.pickForSection(section.environment, choice, tab) },
        onNewGroove = null,
        libraryGrooves = grooves,
        isSongsGroovePicked = groove == null,
        onSongsGroovePicked = { session.pickForSection(section.environment, choice = null, tab = null) },
        onDismiss = onDismiss,
    )
}
