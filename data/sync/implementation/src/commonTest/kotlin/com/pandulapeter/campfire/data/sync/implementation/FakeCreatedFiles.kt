/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation

import com.pandulapeter.campfire.data.sync.implementation.run.CreatedFiles
import com.pandulapeter.campfire.data.sync.implementation.run.folded

/**
 * The marks of the files a test's user put into the library, held in memory. The app marks nothing while no index is
 * there ([isRecording]), and only songs, setlists, and styles, as its storage does.
 */
internal class FakeCreatedFiles : CreatedFiles {

    var isRecording = true

    private val marks = mutableMapOf<SyncKey, Long>()
    private var lastGeneration = 0L

    fun mark(key: SyncKey) {
        if (isRecording && key.kind.isDocument) marks[key.folded()] = ++lastGeneration
    }

    /** What an import says of the files it is about to write, before the first of them. */
    fun announce(keys: Collection<SyncKey>) = keys.forEach(::mark)

    fun isMarked(key: SyncKey) = key.folded() in marks

    override suspend fun marks() = marks.toMap()

    override suspend fun markOf(key: SyncKey) = marks[key.folded()]

    override suspend fun forget(marks: Map<SyncKey, Long>) = marks.forEach { (key, generation) ->
        if (this.marks[key] == generation) this.marks -= key
    }

    override suspend fun clear() = marks.clear()
}
