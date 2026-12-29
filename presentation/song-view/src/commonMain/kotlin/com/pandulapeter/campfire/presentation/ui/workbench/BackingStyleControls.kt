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
import com.pandulapeter.campfire.data.model.style.StyleOrigin
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.fits

/**
 * The Backing screen's style and time signature pills and swing, at the style's head, each pick written into the
 * session's text: a style picked replaces the style edited, named as the style ([BackingSession.pick]), and New style
 * empties it. A time signature refits every style of the text in the song's meter, a section in a meter of its own keeping
 * its styles. The style pill names the style, `*` beside it while it differs from the version picked or saved
 * ([rememberStyleName]).
 */
@Composable
internal fun BackingStyleControls(
    modifier: Modifier,
    style: BackingStyle?,
    reading: BackingDraftReading,
    origin: StyleOrigin?,
    styles: BackingStyles,
    session: BackingSession,
    edits: BackingEdits,
    isLocked: Boolean,
) {
    val timeSignature = reading.timeSignature
    BackingSettingsRow(
        modifier = modifier,
        style = style,
        isEdited = rememberStyleName(styles = styles, style = style, origin = origin)?.isEdited == true,
        styles = reading.styles.filter { it.fits(timeSignature) },
        origin = origin,
        choices = styles.choices.collectAsStateWithLifecycle().value,
        timeSignature = timeSignature,
        // A section in a meter of its own plays styles of that meter, so its style is replaced by one of them.
        styleTimeSignature = style?.let { TimeSignature(it.beats, it.unit) } ?: timeSignature,
        normalizeForSearch = styles.normalizeForSearch,
        libraryStyles = styles,
        onStylePicked = { choice, tab -> session.pick(choice, tab) },
        onNewStyle = rememberNewStyle(session, styles),
        onTimeSignatureChanged = { picked, opening -> edits.changeTimeSignature(timeSignature, picked, opening) },
        onSwingChanged = edits::changeSwing,
        isLocked = isLocked,
    )
}
