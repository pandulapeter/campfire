/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.implementation

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.groove.Groove
import com.pandulapeter.campfire.data.model.recovering
import com.pandulapeter.campfire.data.repository.api.GrooveRepository
import com.pandulapeter.campfire.data.repository.implementation.base.LibraryListRepository
import com.pandulapeter.campfire.data.source.local.api.GrooveLocalSource
import com.pandulapeter.campfire.data.source.local.api.LibraryChanges
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single

/**
 * Modelled on [SetlistRepositoryImpl]: every write holds [writeMutex] and then [libraryFileLock] from finding a name or
 * reading the file to the cache update, as one [NonCancellable] step, since sync writes groove files too and two
 * creations must not be given one free name.
 */
@Single
internal class GrooveRepositoryImpl(
    private val grooveLocalSource: GrooveLocalSource,
    private val libraryFileLock: LibraryFileLock,
    private val libraryChanges: LibraryChanges,
    override val logger: Logger,
) : LibraryListRepository<Groove>(), GrooveRepository {

    override val grooves = dataState

    private val writeMutex = Mutex()

    override fun fileNameOf(item: Groove) = item.fileName

    override suspend fun loadDataFromLocalSource() = grooveLocalSource.loadGrooves()

    override suspend fun loadGroovesIfNeeded() = loadDataIfNeeded()

    override suspend fun rescan() {
        reloadData()
    }

    override suspend fun refresh(fileNames: Set<String>) {
        if (fileNames.isEmpty()) return
        if (grooves.first().data == null) return rescan()
        libraryFileLock.withLock {
            val reloaded = fileNames.mapNotNull { fileName ->
                logger.recovering(
                    describe = { "Could not read the groove \"$fileName\": ${it.message}" },
                    fallback = { null },
                ) { grooveLocalSource.loadGroove(fileName) }
            }
            replaceInCache(fileNames, reloaded)
        }
    }

    override suspend fun loadGroove(fileName: String) = grooveLocalSource.loadGroove(fileName)

    override suspend fun createGroove(text: String) = writing {
        grooveLocalSource.createGroove(text).also(::written)
    }

    override suspend fun saveGroove(fileName: String, text: String, expectedText: String?) = writing {
        if (expectedText != null && grooveLocalSource.loadGroove(fileName)?.text != expectedText) {
            null
        } else {
            grooveLocalSource.saveGroove(fileName, text).also(::written)
        }
    }

    override suspend fun renameGroove(fileName: String, rename: (text: String) -> String?) = writing {
        val groove = grooveLocalSource.loadGroove(fileName)
        if (groove == null) {
            dropFromCache(fileName)
            null
        } else {
            rename(groove.text)?.let { text ->
                grooveLocalSource.renameGroove(fileName, text).also { renamed -> written(renamed, replacing = fileName) }
            }
        }
    }

    override suspend fun parseGroove(fileName: String, text: String) = grooveLocalSource.parseGroove(fileName, text)

    override suspend fun importGroove(groove: Groove, shouldReplace: Boolean) = writing {
        grooveLocalSource.importGroove(groove, shouldReplace).also { libraryChanges.onLibraryChanged() }
    }

    override suspend fun adoptImported(grooves: Collection<Groove>) {
        if (grooves.isEmpty()) return
        if (this.grooves.first().data == null) return rescan()
        replaceInCache(grooves.mapTo(hashSetOf()) { it.fileName }, grooves.associateBy { it.fileName }.values)
    }

    override suspend fun loadGrooveFileSizes() = grooveLocalSource.loadGrooveFileSizes()

    override suspend fun deleteGroove(fileName: String) = writing {
        grooveLocalSource.deleteGroove(fileName)
        dropFromCache(fileName)
        libraryChanges.onLibraryChanged()
    }

    override suspend fun deleteAllGrooves() = writing {
        val remaining = deleteEach(logger, grooveLocalSource.loadGrooveFileSizes().keys, grooveLocalSource::deleteGroove)
        keepOnlyInCache(remaining)
        libraryChanges.onLibraryChanged()
        remaining.throwFirstFailure()
    }

    private fun written(groove: Groove, replacing: String? = null) {
        putInCache(groove, replacing = replacing)
        libraryChanges.onLibraryChanged()
    }

    private suspend fun <T> writing(block: suspend () -> T): T = writeMutex.withLock {
        libraryFileLock.withLock { withContext(NonCancellable) { block() } }
    }
}
