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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.grooveSaveEnabledOf
import com.pandulapeter.campfire.presentation.ui.backing.isGrooveEdited

/**
 * The groove the step grid edits, named over it: the draft's style's [name], and whether it differs from the version it
 * was picked or saved as ([isEdited], `*` beside the name).
 */
internal data class GrooveName(
    val name: String,
    val isEdited: Boolean,
)

/** The draft's [GrooveName], none while it holds no style; never edited where it came from no groove (a song's style). */
@Composable
internal fun rememberGrooveName(grooves: BackingGrooves, style: BackingStyle?, origin: GrooveOrigin?): GrooveName? {
    val builtIns by grooves.builtIns.collectAsStateWithLifecycle()
    return remember(style, origin, builtIns) {
        style?.let { GrooveName(name = it.name, isEdited = isGrooveEdited(style = it, origin = origin, builtIns = builtIns)) }
    }
}

/**
 * Whether the groovebox's menu offers Save and whether it can be pressed ([grooveSaveEnabledOf]), read from the draft's
 * settled text, as its name and `*` are.
 */
@Composable
internal fun rememberGrooveSaveEnabled(grooves: BackingGrooves, session: BackingSession): Boolean? {
    val builtIns by grooves.builtIns.collectAsStateWithLifecycle()
    val library by grooves.grooves.collectAsStateWithLifecycle()
    val songOrigin by session.draft.origin.collectAsStateWithLifecycle()
    val grooveOrigins by session.draft.grooveOrigins.collectAsStateWithLifecycle()
    val editedGroove by session.editedGroove.collectAsStateWithLifecycle()
    val text by session.draft.text.collectAsStateWithLifecycle()
    val settled by session.draft.settled.collectAsStateWithLifecycle()
    val read = settled ?: text
    return remember(read, songOrigin, grooveOrigins, editedGroove, library, builtIns) {
        val reading = read?.let(session.draft::readingOf)
        val style = reading?.grooveNamed(editedGroove)
        val origin = if (style == null || style.name == reading.style?.name) songOrigin else grooveOrigins[style.name]
        grooveSaveEnabledOf(style = style, origin = origin, grooves = library, builtIns = builtIns)
    }
}
