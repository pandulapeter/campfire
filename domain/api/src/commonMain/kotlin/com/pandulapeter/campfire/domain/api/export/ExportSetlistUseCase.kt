/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.export

import com.pandulapeter.campfire.chordpro.edit.ChordProExtra
import com.pandulapeter.campfire.data.model.library.ExportedFile

interface ExportSetlistUseCase {

    /**
     * A zip of the setlist, its document unchanged, and the songs in it, so that importing it elsewhere restores both,
     * with the pictures those songs show under `images/`, each once.
     * Its zip's entries are stamped with the time. [leftOut] is taken out of the songs that leave, with the files only it
     * names, never out of the document, which says how the songs are played and nothing of the kind.
     */
    suspend operator fun invoke(setlistFileName: String, leftOut: Set<ChordProExtra>): ExportedFile?
}
