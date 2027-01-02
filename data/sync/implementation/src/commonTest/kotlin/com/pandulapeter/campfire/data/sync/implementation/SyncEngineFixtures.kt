/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation

import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexDocument
import com.pandulapeter.campfire.data.sync.implementation.run.CreatedFiles
import com.pandulapeter.campfire.data.sync.implementation.run.HeldContentFiles
import com.pandulapeter.campfire.data.sync.implementation.run.SyncEngine
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.model.library.SyncCollections
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.model.sync.SyncProgress
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLocalSource
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import com.pandulapeter.campfire.data.source.local.api.SetlistComparison
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncFolder
import com.pandulapeter.campfire.data.source.remote.api.hashing.localContentHash
import com.pandulapeter.campfire.data.sync.implementation.preferences.SyncedPreferencesDocument

/** The account the engine tests' indexes belong to, as [SyncIndexDocument.accountId] files it. */
internal const val ACCOUNT_ID = "dropbox:someone@example.com"

internal val ORIGINAL = "Original".encodeToByteArray()
internal val HERE = "Edited here".encodeToByteArray()
internal val THERE = "Edited there".encodeToByteArray()

internal val GIG = SyncKey(kind = LibraryCollections.SETLISTS, name = "gig.setlist.json")
internal val GIG_COPY = SyncKey(kind = LibraryCollections.SETLISTS, name = "gig (2).setlist.json")

/** The collections whose documents Campfire's engine asks for references, for the planner tests to plan with. */
internal val CAMPFIRE_REFERENCING = LibrarySyncRules.references.keys

internal fun song(number: Int) = song(name = "song_$number")

internal fun song(name: String) = SyncKey(kind = LibraryCollections.SONGS, name = "$name.cho")

/** Documents kept beside the library that do not count as it ([SyncCollection.countsAsLibrary]). */
internal val MARGINALIA = SyncCollection(
    id = "marginalia",
    matches = { it.endsWith(".margin") },
    maxSize = ImportLimits.MAX_TEXT_FILE_SIZE,
    role = SyncCollection.Role.DOCUMENT,
    countsAsLibrary = false,
)

internal val COLLECTIONS_WITH_MARGINALIA = SyncCollections(all = LibraryCollections.all + MARGINALIA)

/** Campfire's collections with the private notes, which join [LibraryCollections.all] only once the app offers them. */
internal val COLLECTIONS_WITH_NOTES = SyncCollections(all = LibraryCollections.all + LibraryCollections.NOTES + LibraryCollections.NOTE_PICTURES)

internal fun marginalia(count: Int) = (1..count).associate { SyncKey(kind = MARGINALIA, name = "$it.margin") to "Margin $it".encodeToByteArray() }

internal fun foreign(name: String) = SyncKey(kind = LibraryCollections.SONGS, name = name)

/** A file one byte over what a run reads, put into the library from outside the app. */
internal fun tooLarge() = ByteArray((ImportLimits.MAX_TEXT_FILE_SIZE + 1).toInt())

internal fun librarySongs(count: Int) = (1..count).associate { song(it) to "Song $it".encodeToByteArray() }

/** An index that says the last run saw [files] with these contents, at the revision the fake starts from. */
internal fun indexOf(vararg files: Pair<SyncKey, ByteArray>) = SyncIndexDocument.of(
    providerId = SyncProviderId.DROPBOX.id,
    accountId = ACCOUNT_ID,
    lastSyncedAt = 1,
    syncedPreferences = null,
    syncedPreferencesFields = SyncedPreferencesDocument.OWNED_FIELDS,
    index = files.associate { (key, bytes) ->
        key to SyncIndexEntry(localHash = localContentHash(bytes), remoteRevision = "r0")
    },
)

/** One file in step with the fake's revision rather than [indexOf]'s, for the tests that rename it. */
internal fun renamedIndexOf(file: Pair<SyncKey, ByteArray>, revision: String) = SyncIndexDocument.of(
    providerId = SyncProviderId.DROPBOX.id,
    accountId = ACCOUNT_ID,
    lastSyncedAt = 1,
    syncedPreferences = null,
    syncedPreferencesFields = SyncedPreferencesDocument.OWNED_FIELDS,
    index = mapOf(file.first to SyncIndexEntry(localHash = localContentHash(file.second), remoteRevision = revision)),
)

/** An index that says the last run saw [files] as they are, on this device and at the revision the fake holds. */
internal fun syncedIndexOf(files: Map<SyncKey, ByteArray>) = SyncIndexDocument.of(
    providerId = SyncProviderId.DROPBOX.id,
    accountId = ACCOUNT_ID,
    lastSyncedAt = 1,
    syncedPreferences = null,
    syncedPreferencesFields = SyncedPreferencesDocument.OWNED_FIELDS,
    index = files.mapValues { (_, bytes) -> SyncIndexEntry(localHash = localContentHash(bytes), remoteRevision = "r1") },
)

/**
 * One run of a [SyncEngine] built for it, as [ACCOUNT_ID]'s, answering every question with [SyncDeletionPolicy.ASK]
 * unless a test says otherwise. Everything else a test needs to see or change is a parameter, so that each test names
 * only what it is about.
 */
internal suspend fun synchronize(
    local: LibraryFileLocalSource,
    provider: SyncFolder,
    document: SyncIndexDocument,
    setlistComparison: SetlistComparison = NoSetlistComparison,
    lock: LibraryFileLock = LibraryFileLock(),
    createdFiles: CreatedFiles = (local as? FakeLibraryFileLocalSource)?.createdFiles ?: FakeCreatedFiles(),
    plantedContentHash: suspend (SyncKey) -> String? = { null },
    logger: Logger = Logger.Standard,
    accountId: String = ACCOUNT_ID,
    onIndexChanged: suspend (snapshot: () -> SyncIndexDocument) -> Unit = {},
    onLocalFileChanged: suspend (SyncKey) -> Unit = {},
    onTransfersStarting: suspend (snapshot: () -> SyncIndexDocument) -> Unit = {},
    deletionPolicy: SyncDeletionPolicy = SyncDeletionPolicy.ASK,
    heldPictures: () -> Set<String> = { emptySet() },
    restorablePictures: () -> Set<String>? = { emptySet() },
    onProgress: (SyncProgress) -> Unit = {},
    collections: SyncCollections = LibraryCollections.all,
) = SyncEngine(
    libraryFileLocalSource = local,
    libraryFileLock = lock,
    createdFiles = createdFiles,
    references = LibrarySyncRules.references,
    conflictPolicies = LibrarySyncRules.conflictPolicies(setlistComparison),
    plantedContentHash = plantedContentHash,
    documentReferences = LibrarySyncRules.documentReferences(setlistComparison),
    logger = logger,
    collections = collections,
    largeFileThreshold = LibraryCollections.LARGE_FILE_THRESHOLD,
    folderDocument = preferencesDocument(local),
    imageWritesGates = mapOf(LibraryCollections.FILES to { block -> block(HeldContentFiles(named = heldPictures(), restorable = restorablePictures())) }),
).synchronize(
    provider = provider,
    document = document,
    accountId = accountId,
    onProgress = onProgress,
    onIndexChanged = onIndexChanged,
    onLocalFileChanged = onLocalFileChanged,
    onTransfersStarting = onTransfersStarting,
    deletionPolicy = deletionPolicy,
)

/**
 * A save the way the song and setlist repositories make one: under [lock], from what it checks the file against to
 * its write, which goes straight into the map rather than through the hooks a test stands in the engine's own
 * writes with. The repositories' half, that they take the lock at all, is tested in `SongRepositoryImplTest` and
 * `SetlistRepositoryImplTest`.
 */
internal suspend fun saveUnderTheLock(lock: LibraryFileLock, local: FakeLibraryFileLocalSource, key: SyncKey, bytes: ByteArray) =
    lock.withLock { local.files[key] = bytes }
