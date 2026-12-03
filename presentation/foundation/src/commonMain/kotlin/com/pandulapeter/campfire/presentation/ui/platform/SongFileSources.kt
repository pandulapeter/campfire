/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import com.pandulapeter.campfire.chordpro.edit.ChordProAttachments
import com.pandulapeter.campfire.chordpro.edit.ChordProImages
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.decodeLibraryText

/** The files this one names where it is a ChordPro song that was read, its pictures and its attachments; none for any other. */
internal val ImportedFile.songFileSources: Set<String>
    get() = if (LibraryFiles.isSongFileName(name) && bytes.isNotEmpty()) {
        bytes.decodeLibraryText().let { ChordProImages.referencedSources(it) + ChordProAttachments.referencedSources(it) }
    } else {
        emptySet()
    }
