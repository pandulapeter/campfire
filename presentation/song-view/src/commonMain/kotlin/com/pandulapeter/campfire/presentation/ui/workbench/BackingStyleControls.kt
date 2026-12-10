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
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.fits

/**
 * The Backing screen's style and time signature pills and swing, at the groove's head, each pick written into the
 * session's text: a style picked replaces the groove edited, named as the style ([BackingSession.pick]), and New groove
 * empties it. A time signature refits every groove of the text in the song's meter, a section in a meter of its own keeping
 * its grooves. The style pill names the groove, `*` beside it while it differs from the version picked or saved
 * ([rememberGrooveName]).
 */
@Composable
internal fun BackingStyleControls(
    modifier: Modifier,
    style: BackingStyle?,
    reading: BackingDraftReading,
    origin: GrooveOrigin?,
    grooves: BackingGrooves,
    session: BackingSession,
    edits: BackingEdits,
) {
    val timeSignature = reading.timeSignature
    BackingSettingsRow(
        modifier = modifier,
        style = style,
        isEdited = rememberGrooveName(grooves = grooves, style = style, origin = origin)?.isEdited == true,
        grooves = reading.grooves.filter { it.fits(timeSignature) },
        origin = origin,
        choices = grooves.choices.collectAsStateWithLifecycle().value,
        timeSignature = timeSignature,
        // A section in a meter of its own plays grooves of that meter, so its groove is replaced by one of them.
        grooveTimeSignature = style?.let { TimeSignature(it.beats, it.unit) } ?: timeSignature,
        normalizeForSearch = grooves.normalizeForSearch,
        libraryGrooves = grooves,
        onGroovePicked = { choice, tab -> session.pick(choice, tab) },
        onNewGroove = rememberNewGroove(session),
        onTimeSignatureChanged = { picked, opening -> edits.changeTimeSignature(timeSignature, picked, opening) },
        onSwingChanged = edits::changeSwing,
    )
}
