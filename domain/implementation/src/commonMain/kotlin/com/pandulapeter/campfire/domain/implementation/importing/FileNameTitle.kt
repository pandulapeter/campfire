/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.importing

import com.pandulapeter.campfire.chordpro.ChordProParser

/**
 * This converted song with [fileTitle], the name of the file it came in, written as its title where it names none: the
 * library's file name keeps neither the capitals nor the spaces the import's review showed. Only for a text the import
 * writes anew: a ChordPro file is imported as it is, and a page's text has no file whose name anybody chose.
 */
internal fun String.titledIfUntitled(fileTitle: String): String {
    val title = fileTitle.replace('{', '(').replace('}', ')').trim()
    return if (title.isEmpty() || !ChordProParser.parseMetadata(this).title.isNullOrBlank()) this else "{title: $title}\n$this"
}
