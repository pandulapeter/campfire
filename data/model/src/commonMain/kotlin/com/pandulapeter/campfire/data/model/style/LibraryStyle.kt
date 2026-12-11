/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.style

/**
 * One `*.style` file in the library: a backing style the user saved, so that any song can use it. The file holds the
 * style block alone (an `{x_campfire_start_of_style}` line, its track and fill lines, and an `{x_campfire_end_of_style}`
 * line), as `:libs:chordpro`'s `ChordProBacking.linesOf` writes them, which [text] is; a song using it copies the block into its own file.
 */
data class LibraryStyle(
    /** The file name inside the styles directory, extension included. Unique, and the identity of the style. */
    val fileName: String,
    /** The style's own name, its `label` attribute, which names the file; the file's base name where the text names none. */
    val name: String,
    val text: String,
    /** The size of the file in bytes. */
    val size: Long,
)
