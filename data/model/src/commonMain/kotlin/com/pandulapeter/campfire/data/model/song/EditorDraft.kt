/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.song

/**
 * The editor's unsaved text as it is kept outside the library.
 *
 * @property startingTextHash The [songTextHash] of what the file held when the typing started, by which a Save tells whether
 *   somebody else has changed the file since. Null where nothing says: a song with no file, and a draft from a version
 *   that did not keep it.
 * @property isSetAside Whether no start reopens the editor on the text by itself, since the last one that did saw an error: the
 *   user is asked instead.
 * @property isDrawing Whether [text] is the song with the strokes being drawn on it when the app ended, rather than typed: written
 *   by the next start where the song is still what it was, else a text set aside like any other.
 * @property setAside The draft nobody has answered for yet, kept beside what was typed since.
 */
data class EditorDraft(
    val fileName: String,
    val text: String,
    val startingTextHash: String? = null,
    val isSetAside: Boolean = false,
    val isDrawing: Boolean = false,
    val setAside: EditorDraft? = null,
) {
    /** This one and every one [setAside] under it. */
    val all get() = generateSequence(this) { it.setAside }
}
