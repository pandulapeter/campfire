/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.controls.key

/** The first line of the key chip ([KeyChipContent]), see [KeyChipText.keyLine]. */
enum class KeyChipLine {

    /** The key and the small muted words naming it ("Key of G (+1)", "Em shapes"), see [keyLabelOf]. */
    LABELLED_KEY,

    /**
     * The semitones of a song that names no key, after the bare label ("Key +2", "Key ?" where it is not transposed): the
     * template's words around them would name "+2" as a key.
     */
    LABELLED_SEMITONES,

    /** The label alone, muted at the key's size: a song with neither a key nor a capo whose chip opens the Playing sheet. */
    LABEL_ALONE,

    /** No first line: a song with a capo and no key, whose capo is the chip's only line. */
    NONE,
    ;

    /** Whether this line, with the capo or alone, is the chip's only one, drawn as one crossfading text. */
    val isSingleLine get() = this == LABEL_ALONE || this == NONE
}
