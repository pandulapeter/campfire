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
import com.pandulapeter.campfire.data.model.style.LibraryStyle
import com.pandulapeter.campfire.data.model.recovering
import com.pandulapeter.campfire.data.repository.api.StyleRepository
import com.pandulapeter.campfire.data.repository.implementation.base.LibraryListRepository
import com.pandulapeter.campfire.data.source.local.api.StyleLocalSource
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
 * reading the file to the cache update, as one [NonCancellable] step, since sync writes style files too and two
 * creations must not be given one free name.
 */
@Single
internal class StyleRepositoryImpl(
    private val styleLocalSource: StyleLocalSource,
    private val libraryFileLock: LibraryFileLock,
    private val libraryChanges: LibraryChanges,
    override val logger: Logger,
) : LibraryListRepository<LibraryStyle>(), StyleRepository {

    override val styles = dataState

    private val writeMutex = Mutex()

    override fun fileNameOf(item: LibraryStyle) = item.fileName

    override suspend fun loadDataFromLocalSource() = styleLocalSource.loadStyles()

    override suspend fun loadStylesIfNeeded() = loadDataIfNeeded()

    override suspend fun rescan() {
        reloadData()
    }

    override suspend fun refresh(fileNames: Set<String>) {
        if (fileNames.isEmpty()) return
        if (styles.first().data == null) return rescan()
        libraryFileLock.withLock {
            val reloaded = fileNames.mapNotNull { fileName ->
                logger.recovering(
                    describe = { "Could not read the style \"$fileName\": ${it.message}" },
                    fallback = { null },
                ) { styleLocalSource.loadStyle(fileName) }
            }
            replaceInCache(fileNames, reloaded)
        }
    }

    override suspend fun loadStyle(fileName: String) = styleLocalSource.loadStyle(fileName)

    override suspend fun createStyle(text: String) = writing {
        styleLocalSource.createStyle(text).also(::written)
    }

    override suspend fun saveStyle(fileName: String, text: String, expectedText: String?) = writing {
        if (expectedText != null && styleLocalSource.loadStyle(fileName)?.text != expectedText) {
            null
        } else {
            styleLocalSource.saveStyle(fileName, text).also(::written)
        }
    }

    override suspend fun renameStyle(fileName: String, rename: (text: String) -> String?) = writing {
        val style = styleLocalSource.loadStyle(fileName)
        if (style == null) {
            dropFromCache(fileName)
            null
        } else {
            rename(style.text)?.let { text ->
                moving { styleLocalSource.renameStyle(fileName, text) }.also { renamed -> written(renamed, replacing = fileName) }
            }
        }
    }

    override suspend fun parseStyle(fileName: String, text: String) = styleLocalSource.parseStyle(fileName, text)

    override suspend fun importStyle(style: LibraryStyle, shouldReplace: Boolean) = writing {
        styleLocalSource.importStyle(style, shouldReplace).also { libraryChanges.onLibraryChanged() }
    }

    override suspend fun adoptImported(styles: Collection<LibraryStyle>) {
        if (styles.isEmpty()) return
        if (this.styles.first().data == null) return rescan()
        replaceInCache(styles.mapTo(hashSetOf()) { it.fileName }, styles.associateBy { it.fileName }.values)
    }

    override suspend fun loadStyleFileSizes() = styleLocalSource.loadStyleFileSizes()

    override suspend fun deleteStyle(fileName: String) = writing {
        styleLocalSource.deleteStyle(fileName)
        dropFromCache(fileName)
        libraryChanges.onLibraryChanged()
    }

    override suspend fun deleteAllStyles() = writing {
        val remaining = deleteEach(logger, styleLocalSource.loadStyleFileSizes().keys, styleLocalSource::deleteStyle)
        keepOnlyInCache(remaining)
        libraryChanges.onLibraryChanged()
        remaining.throwFirstFailure()
    }

    private fun written(style: LibraryStyle, replacing: String? = null) {
        putInCache(style, replacing = replacing)
        libraryChanges.onLibraryChanged()
    }

    private suspend fun <T> writing(block: suspend () -> T): T = writeMutex.withLock {
        libraryFileLock.withLock { withContext(NonCancellable) { block() } }
    }
}
