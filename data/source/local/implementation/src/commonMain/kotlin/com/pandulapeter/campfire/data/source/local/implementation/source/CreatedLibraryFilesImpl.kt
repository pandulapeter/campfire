/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.source

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.recovering
import com.pandulapeter.campfire.data.source.local.api.CreatedLibraryFiles
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.PlatformStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import org.koin.core.annotation.Single

/**
 * The marks as a JSON list of paths beside the sync index, out of the device backup as the index is: a restored device has
 * neither and meets every file for the first time. Read once, since only this process writes it.
 */
@Single
internal class CreatedLibraryFilesImpl(
    platformStorage: PlatformStorage,
    private val logger: Logger,
) : CreatedLibraryFiles {

    private val fileStorage = platformStorage.files
    private val mutex = Mutex()
    private var loaded: MutableMap<String, Long>? = null
    private var lastGeneration = 0L

    override suspend fun marks() = mutex.withLock { load().toMap() }

    override suspend fun markAt(path: String) = mutex.withLock { load()[path] }

    override suspend fun forget(marks: Map<String, Long>) {
        if (marks.isEmpty()) return
        mutex.withLock {
            logger.recovering(
                describe = { "Could not remove the marks of files sync has carried up: ${it.message}" },
                fallback = {},
            ) {
                val current = load()
                val settled = marks.filter { (path, generation) -> current[path] == generation }.keys
                if (settled.isNotEmpty()) {
                    save(current.keys - settled)
                    current -= settled
                }
            }
        }
    }

    override suspend fun clear() = mutex.withLock {
        fileStorage.delete(StorageDirectory.PREFERENCES, FILE_NAME)
        loaded = mutableMapOf()
    }

    /**
     * Marks the files at [paths], all in one write, and none where every one is marked already: only their generations are
     * new then, which keeps a run that read them before the files were there from removing them.
     */
    suspend fun mark(paths: Collection<String>) = mutex.withLock {
        if (paths.isEmpty() || !fileStorage.exists(StorageDirectory.PREFERENCES, SYNC_INDEX_FILE_NAME)) return@withLock
        val current = load()
        // The disk before the memory, so that a refused write leaves neither the mark nor the file.
        if (!current.keys.containsAll(paths)) save(current.keys + paths)
        val generation = ++lastGeneration
        paths.forEach { current[it] = generation }
    }

    private suspend fun load() = loaded ?: fileStorage.readText(StorageDirectory.PREFERENCES, FILE_NAME)?.let { text ->
        logger.recovering(
            describe = { "Could not decode the marks of created files: ${it.message}" },
            fallback = { emptyList() },
        ) { Json.decodeFromString<List<String>>(text) }
    }.orEmpty().associateWithTo(mutableMapOf()) { ++lastGeneration }.also { loaded = it }

    private suspend fun save(paths: Set<String>) = if (paths.isEmpty()) {
        fileStorage.delete(StorageDirectory.PREFERENCES, FILE_NAME)
    } else {
        fileStorage.writeText(StorageDirectory.PREFERENCES, FILE_NAME, Json.encodeToString(paths))
    }

    private companion object {
        const val FILE_NAME = "sync-created-files.json"
    }
}
