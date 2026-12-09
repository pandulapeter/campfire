/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.panes

import androidx.compose.runtime.saveable.Saver
import com.pandulapeter.campfire.presentation.resources.save

/**
 * Which of the editor's panes it shows: the text ([EDIT]), the preview, both side by side ([SPLIT]), or the song
 * edited as it is drawn ([VISUAL]), its groove, tempo, sections, chords, and grids. [SPLIT] needs a window wide enough for both and is the choice a
 * window that has the room opens with, since seeing the song take shape is the reason the preview exists at all.
 */
enum class EditorPanes {
    EDIT, PREVIEW, SPLIT, VISUAL;

    companion object {
        /**
         * Saved by name rather than left to the automatic saver, which only stores what a platform can serialize.
         *
         * This deliberately does not delegate to the enum's generated [valueOf]: a Linux desktop release once reached
         * it with a class the JVM no longer recognised as an enum while restoring the editor. Looking in the generated
         * entries instead does not ask the JVM to inspect enum metadata, and keeps saving and restoring consistent if a
         * build tool changes the entries' names.
         */
        val Saver = Saver<EditorPanes, String>(
            save = { it.name },
            restore = { savedName -> entries.firstOrNull { it.name == savedName } },
        )
    }
}

/**
 * The panes shown for the [selected] ones: Split only where two panes fit, the choice surviving a window that narrows
 * and widens again rather than being forgotten the moment it cannot be honored, and the Visual pane only while it is
 * offered ([isBackingOffered], the Backing tracks switch), the text in its place otherwise.
 */
fun shownPanes(selected: EditorPanes, hasRoomForSplitPanes: Boolean, isBackingOffered: Boolean) = when {
    selected == EditorPanes.SPLIT && !hasRoomForSplitPanes -> EditorPanes.EDIT
    selected == EditorPanes.VISUAL && !isBackingOffered -> EditorPanes.EDIT
    else -> selected
}

/** Whether these panes show the text field, which the insertions, the search, and the field's own keys act on. */
val EditorPanes.isFieldShown get() = this == EditorPanes.EDIT || this == EditorPanes.SPLIT
