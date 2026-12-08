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

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.groove.Groove
import com.pandulapeter.campfire.data.repository.api.GrooveRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Records what sync asks of the grooves, as [RecordingSetlistRepository] does of the setlists. */
internal class RecordingGrooveRepository : GrooveRepository {

    var rescanCount = 0
    val refreshed = mutableListOf<String>()

    override val grooves: Flow<DataState<List<Groove>>> = MutableStateFlow(DataState.Idle(emptyList()))

    override suspend fun loadGroovesIfNeeded(): List<Groove>? = throw UnsupportedOperationException()

    override suspend fun rescan() {
        rescanCount++
    }

    override suspend fun refresh(fileNames: Set<String>) {
        refreshed += fileNames
    }

    override suspend fun loadGroove(fileName: String): Groove? = throw UnsupportedOperationException()

    override suspend fun createGroove(text: String): Groove = throw UnsupportedOperationException()

    override suspend fun saveGroove(fileName: String, text: String, expectedText: String?): Groove? = throw UnsupportedOperationException()

    override suspend fun renameGroove(fileName: String, rename: (text: String) -> String?): Groove? = throw UnsupportedOperationException()

    override suspend fun parseGroove(fileName: String, text: String): Groove = throw UnsupportedOperationException()

    override suspend fun importGroove(groove: Groove, shouldReplace: Boolean): Groove = throw UnsupportedOperationException()

    override suspend fun adoptImported(grooves: Collection<Groove>): Unit = throw UnsupportedOperationException()

    override suspend fun loadGrooveFileSizes(): Map<String, Long> = throw UnsupportedOperationException()

    override suspend fun deleteGroove(fileName: String): Unit = throw UnsupportedOperationException()

    override suspend fun deleteAllGrooves(): Unit = throw UnsupportedOperationException()
}
