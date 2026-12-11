/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.data.model.style.LibraryStyle

/** A question a save of the Backing screen's style waits on, see [BackingStyles.saving]. */
@Immutable
sealed interface StyleSaving {

    /** A name asked: the new style's (Save as new…), offered [name], or the new song's title ([isSong], Save as song…). */
    data class Naming(val isSong: Boolean, val name: String) : StyleSaving

    /** Save as new on a [name] the library's [libraryStyle] already takes: Replace it, or another name. */
    data class NameTaken(val name: String, val libraryStyle: LibraryStyle) : StyleSaving

    /**
     * Save over the style [name]d, whose file [fileName] changed since the draft took it (a sync download): written over
     * only when asked.
     */
    data class Changed(val fileName: String, val name: String) : StyleSaving
}
