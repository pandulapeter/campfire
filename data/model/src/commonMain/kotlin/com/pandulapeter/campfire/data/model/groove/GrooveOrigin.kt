/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.groove

/**
 * Where the Backing screen's groove came from, kept beside its draft, which is only ChordPro text and cannot say: what
 * the groove is named by over the step grid, what its `*` compares it with, and what Save writes over.
 */
sealed interface GrooveOrigin {

    /** A built-in style, by the id a `{x_campfire_groove}` line stores; never written over. */
    data class BuiltIn(val id: String) : GrooveOrigin

    /**
     * A groove of the library, by its [fileName], and the [text] its file held when it was picked or last saved: what
     * Save passes as the text it expects to write over, so that a sync download in between is never overwritten silently.
     */
    data class Library(val fileName: String, val text: String) : GrooveOrigin
}
