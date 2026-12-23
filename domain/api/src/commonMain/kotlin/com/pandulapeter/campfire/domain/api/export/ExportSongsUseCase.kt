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

interface ExportSongsUseCase {

    /**
     * A single song leaves as the `.cho` file it already is and several as a zip, unless [isArchive] asks for a zip
     * whatever the count: the songs ticked in the selection mode, whose export screen promised one. A single song that
     * shows a picture the library holds is a zip too, named after it, holding the song and the pictures it shows under
     * `images/`; every zip carries the pictures its songs show there, each once. Null when none of
     * them can be read. [rewrite] is given each song's file name and text as read and answers the text that goes out, the
     * same text for the file as it is stored. [leftOut] is then taken out of it, for the copy that leaves alone: a picture or
     * an attachment no exported song names any more does not go out either, so a song left with none is its file again.
     */
    suspend operator fun invoke(
        fileNames: List<String>,
        isArchive: Boolean,
        leftOut: Set<ChordProExtra>,
        rewrite: (fileName: String, text: String) -> String,
    ): ExportedFile?
}
