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
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_new_groove
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.GrooveStart
import com.pandulapeter.campfire.presentation.ui.backing.fits

/**
 * The workbench's style and time signature pills and swing, at the groove's head, each pick written into the session's
 * text: on the Backing screen a style picked replaces the groove edited, named as the style ([BackingSession.pick]), and
 * New groove empties it; a song's groove ([isSongs], the song editor's) is poured into instead, as song details' groove
 * sheet does, keeping its name, From scratch emptying it ([BackingSession.pour]). A time signature refits every groove of
 * the text in the song's meter, a section in a meter of its own keeping its grooves.
 */
@Composable
internal fun BackingStyleControls(
    modifier: Modifier,
    style: BackingStyle?,
    reading: BackingDraftReading,
    origin: GrooveOrigin?,
    grooves: BackingGrooves,
    isSongs: Boolean,
    session: BackingSession,
    edits: BackingEdits,
) {
    val timeSignature = reading.timeSignature
    val blankName = stringResource(Res.string.backing_new_groove)
    val newGroove = rememberNewGroove(session)
    BackingSettingsRow(
        modifier = modifier,
        style = style,
        grooves = reading.grooves.filter { it.fits(timeSignature) },
        origin = origin,
        choices = grooves.choices.collectAsStateWithLifecycle().value,
        timeSignature = timeSignature,
        // A section in a meter of its own plays grooves of that meter, so its groove is replaced by one of them.
        grooveTimeSignature = style?.let { TimeSignature(it.beats, it.unit) } ?: timeSignature,
        normalizeForSearch = grooves.normalizeForSearch,
        libraryGrooves = grooves,
        onGroovePicked = if (isSongs) {
            { choice, tab -> session.pour(GrooveStart.StartingPoint(choice, tab)) }
        } else {
            { choice, tab -> session.pick(choice, tab) }
        },
        onNewGroove = newGroove.takeUnless { isSongs },
        onFromScratch = if (isSongs) {
            { session.pour(GrooveStart.Blank(blankName)) }
        } else {
            null
        },
        onTimeSignatureChanged = { picked, opening ->
            if (picked != timeSignature) {
                println("Backing time signature changed: $picked")
                edits.change(merge = opening) { current -> BackingDraftText.withTimeSignature(current, picked, opening.styles) }
            }
        },
        onSwingChanged = edits::changeSwing,
        isSongs = isSongs,
    )
}
