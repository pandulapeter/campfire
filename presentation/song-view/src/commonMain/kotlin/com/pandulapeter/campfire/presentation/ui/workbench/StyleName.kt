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
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.data.model.style.StyleOrigin
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.styleSaveEnabledOf
import com.pandulapeter.campfire.presentation.ui.backing.isStyleEdited

/**
 * The style the step grid edits, named on its style pill: the draft's style's [name], and whether it differs from the
 * version it was picked or saved as ([isEdited], `*` beside the name).
 */
internal data class StyleName(
    val name: String,
    val isEdited: Boolean,
)

/** The draft's [StyleName], none while it holds no style; never edited where it came from no style (a song's style). */
@Composable
internal fun rememberStyleName(styles: BackingStyles, style: BackingStyle?, origin: StyleOrigin?): StyleName? {
    val builtIns by styles.builtIns.collectAsStateWithLifecycle()
    return remember(style, origin, builtIns) {
        style?.let { StyleName(name = it.name, isEdited = isStyleEdited(style = it, origin = origin, builtIns = builtIns)) }
    }
}

/**
 * Whether the groovebox's menu offers Save and whether it can be pressed ([styleSaveEnabledOf]), read from the draft's
 * settled text, as its name and `*` are.
 */
@Composable
fun rememberStyleSaveEnabled(styles: BackingStyles, session: BackingSession): Boolean? {
    val builtIns by styles.builtIns.collectAsStateWithLifecycle()
    val library by styles.styles.collectAsStateWithLifecycle()
    val songOrigin by session.draft.origin.collectAsStateWithLifecycle()
    val styleOrigins by session.draft.styleOrigins.collectAsStateWithLifecycle()
    val editedStyleName by session.editedStyleName.collectAsStateWithLifecycle()
    val text by session.draft.text.collectAsStateWithLifecycle()
    val settled by session.draft.settled.collectAsStateWithLifecycle()
    val read = settled ?: text
    return remember(read, songOrigin, styleOrigins, editedStyleName, library, builtIns) {
        val reading = read?.let(session.draft::readingOf)
        val style = reading?.styleNamed(editedStyleName)
        val origin = if (style == null || style.name == reading.style?.name) songOrigin else styleOrigins[style.name]
        styleSaveEnabledOf(style = style, origin = origin, styles = library, builtIns = builtIns)
    }
}
