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
import com.pandulapeter.campfire.data.model.style.LibraryStyle
import com.pandulapeter.campfire.data.repository.api.StyleRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Records what sync asks of the styles, as [RecordingSetlistRepository] does of the setlists. */
internal class RecordingStyleRepository : StyleRepository {

    var rescanCount = 0
    val refreshed = mutableListOf<String>()

    override val styles: Flow<DataState<List<LibraryStyle>>> = MutableStateFlow(DataState.Idle(emptyList()))

    override suspend fun loadStylesIfNeeded(): List<LibraryStyle>? = throw UnsupportedOperationException()

    override suspend fun rescan() {
        rescanCount++
    }

    override suspend fun refresh(fileNames: Set<String>) {
        refreshed += fileNames
    }

    override suspend fun loadStyle(fileName: String): LibraryStyle? = throw UnsupportedOperationException()

    override suspend fun createStyle(text: String): LibraryStyle = throw UnsupportedOperationException()

    override suspend fun saveStyle(fileName: String, text: String, expectedText: String?): LibraryStyle? = throw UnsupportedOperationException()

    override suspend fun renameStyle(fileName: String, rename: (text: String) -> String?): LibraryStyle? = throw UnsupportedOperationException()

    override suspend fun parseStyle(fileName: String, text: String): LibraryStyle = throw UnsupportedOperationException()

    override suspend fun importStyle(style: LibraryStyle, shouldReplace: Boolean): LibraryStyle = throw UnsupportedOperationException()

    override suspend fun adoptImported(styles: Collection<LibraryStyle>): Unit = throw UnsupportedOperationException()

    override suspend fun loadStyleFileSizes(): Map<String, Long> = throw UnsupportedOperationException()

    override suspend fun deleteStyle(fileName: String): Unit = throw UnsupportedOperationException()

    override suspend fun deleteAllStyles(): Unit = throw UnsupportedOperationException()
}
