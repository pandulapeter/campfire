/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.backup

import com.pandulapeter.campfire.chordpro.convert.ChordSheetTooLargeException
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import kotlinx.coroutines.yield

/**
 * What another app's library says it holds, each as the file [translate] makes of it under the name [nameOf] gives, or as
 * one left unread by that name ([translated]): whatever an import read is either brought in or reported. So what is left
 * out on purpose (a song deleted there) is taken out before this, never answered null for.
 */
internal suspend inline fun <T> Iterable<T>.translatedOrUnread(nameOf: (T) -> String, translate: (item: T, name: String) -> ImportedFile?): List<ImportedFile> =
    map { item -> nameOf(item).let { name -> translated(name) { translate(item, name) } } }

/**
 * The file [translate] makes of one song or set of a library, or one left unread as [name] where it makes none or the song
 * is too long to convert, which is that song's trouble alone and never the library's. A library of hundreds of songs takes
 * seconds in a browser, whose page has only the one thread, and longer than anyone waits after a Cancel, so each song
 * gives way first.
 */
internal suspend inline fun translated(name: String, translate: () -> ImportedFile?): ImportedFile = try {
    yield()
    translate() ?: ImportedFile.unread(name, ImportedFile.UnreadReason.COULD_NOT_READ)
} catch (_: ChordSheetTooLargeException) {
    ImportedFile.unread(name, ImportedFile.UnreadReason.TOO_LARGE)
}
