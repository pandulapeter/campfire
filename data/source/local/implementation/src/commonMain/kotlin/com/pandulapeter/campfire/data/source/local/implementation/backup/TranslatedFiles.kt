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

import com.pandulapeter.campfire.data.model.importing.ImportedFile

/**
 * What another app's library says it holds, each as the file [translate] makes of it, or else, where it makes none, as one
 * left unread by the name [nameOf] gives: whatever an import read is either brought in or reported. So what is left out on
 * purpose (a song deleted there) is taken out before this, never answered null for.
 */
internal inline fun <T> Iterable<T>.translatedOrUnread(nameOf: (T) -> String, translate: (T) -> ImportedFile?): List<ImportedFile> =
    map { translate(it) ?: ImportedFile.unread(nameOf(it), ImportedFile.UnreadReason.COULD_NOT_READ) }
