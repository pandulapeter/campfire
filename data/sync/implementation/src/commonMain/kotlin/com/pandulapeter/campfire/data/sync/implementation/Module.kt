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

import com.pandulapeter.campfire.data.sync.implementation.connection.LibraryMovedNotes
import com.pandulapeter.campfire.data.sync.implementation.followed.FollowedLinksDocument
import com.pandulapeter.campfire.data.sync.implementation.followed.FollowedLinksStep
import com.pandulapeter.campfire.data.sync.implementation.merge.MergedFolderDocument
import com.pandulapeter.campfire.data.sync.implementation.preferences.SyncedPreferencesCodec
import com.pandulapeter.campfire.data.sync.implementation.run.CreatedFiles
import com.pandulapeter.campfire.data.sync.implementation.run.HeldContentFiles
import com.pandulapeter.campfire.data.sync.implementation.run.SyncEngine
import com.pandulapeter.campfire.data.sync.implementation.scheduling.SyncRunSteps
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedCopyBuilder
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedCopyStep
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedCopyContents
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedCopySync
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksFormat
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksJournal
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksMerge
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksMirror
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksRegistry
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.repository.api.ImageRepository
import com.pandulapeter.campfire.data.repository.api.RecentlyDeletedRepository
import com.pandulapeter.campfire.data.repository.api.UserPreferencesRepository
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLocalSource
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import com.pandulapeter.campfire.data.source.local.api.SetlistComparison
import com.pandulapeter.campfire.data.source.remote.api.sync.FolderDocumentMerges
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Module
import org.koin.core.annotation.Single
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.TimeSource

@Module
@ComponentScan
object DataSyncModule {

    /**
     * Built here rather than declared on the class, since the scope, the clocks and the dispatcher are exactly what
     * sync's tests replace with the test scheduler's.
     */
    @OptIn(ExperimentalTime::class)
    @Single
    internal fun syncEnvironment(logger: Logger): SyncEnvironment = SyncEnvironment(
        context = SupervisorJob() + Dispatchers.Default,
        timeSource = TimeSource.Monotonic,
        clock = Clock.System,
        computation = Dispatchers.Default,
        logger = logger,
    )

    /**
     * Built here rather than declared on the class, so that its tests keep the constructor with the default lookup:
     * the Koin compiler plugin would hand an annotated class that default rather than this lookup, and a demo file
     * this device planted would then never yield to the cloud folder's version. The collections, what their documents
     * reference and when they conflict ([LibrarySyncRules]), and the limit for a large file are Campfire's, which the
     * engine knows nothing of.
     */
    @Single
    internal fun syncEngine(
        libraryFileLocalSource: LibraryFileLocalSource,
        libraryFileLock: LibraryFileLock,
        createdFiles: CreatedFiles,
        setlistComparison: SetlistComparison,
        userPreferencesRepository: UserPreferencesRepository,
        imageRepository: ImageRepository,
        recentlyDeletedRepository: RecentlyDeletedRepository,
        folderDocument: MergedFolderDocument<*>,
        logger: Logger,
    ): SyncEngine = SyncEngine(
        libraryFileLocalSource = libraryFileLocalSource,
        libraryFileLock = libraryFileLock,
        createdFiles = createdFiles,
        references = LibrarySyncRules.references,
        conflictPolicies = LibrarySyncRules.conflictPolicies(setlistComparison),
        plantedContentHash = { key -> userPreferencesRepository.loadUserPreferencesIfNeeded()?.demoLibraryContentHashes?.get(key.path) },
        documentReferences = LibrarySyncRules.documentReferences(setlistComparison),
        logger = logger,
        collections = LibraryCollections.all,
        largeFileThreshold = LibraryCollections.LARGE_FILE_THRESHOLD,
        folderDocument = folderDocument,
        imageWritesGates = mapOf(
            LibraryCollections.FILES to { block ->
                imageRepository.withImagesKept { writer ->
                    block(HeldContentFiles(named = writer.heldNames, restorable = recentlyDeletedRepository.heldFileNames()))
                }
            },
        ),
    )

    /**
     * Campfire's folder document, `preferences.json` ([SyncedPreferencesCodec]), built here since the codec over
     * [UserPreferencesRepository] is Campfire's and the merge knows nothing of it. One instance for the whole app, which
     * its own writes are recognized by.
     */
    @Single
    internal fun folderDocument(
        userPreferencesRepository: UserPreferencesRepository,
        libraryFileLocalSource: LibraryFileLocalSource,
        logger: Logger,
    ): MergedFolderDocument<*> = MergedFolderDocument(
        codec = SyncedPreferencesCodec(userPreferencesRepository),
        libraryFileLocalSource = libraryFileLocalSource,
        logger = logger,
    )

    /**
     * Built here rather than declared on the class, since the build number it compares copies by is a constant of this
     * build that Koin cannot inject, and one its tests choose.
     */
    @Single
    internal fun sharedCopySync(
        libraryFileLocalSource: LibraryFileLocalSource,
        contents: SharedCopyContents,
        builder: SharedCopyBuilder,
        registry: SharedLinksRegistry,
        mirror: SharedLinksMirror,
        journal: SharedLinksJournal,
        logger: Logger,
    ): SharedCopySync = SharedCopySync(
        libraryFileLocalSource = libraryFileLocalSource,
        contents = contents,
        builder = builder,
        registry = registry,
        mirror = mirror,
        journal = journal,
        logger = logger,
        buildNumber = CAMPFIRE_BUILD_NUMBER,
    )

    /**
     * What a run brings up to date after the library files, in order: the folder's moved note, read first since it only
     * reads, then Campfire's shared links and the links the user follows.
     */
    @Single
    internal fun syncRunSteps(libraryMovedNotes: LibraryMovedNotes, sharedCopyStep: SharedCopyStep, followedLinksStep: FollowedLinksStep): SyncRunSteps =
        SyncRunSteps(all = listOf(libraryMovedNotes, sharedCopyStep, followedLinksStep))

    /**
     * The folder documents a provider merges where it holds two versions of one (Google Drive's two library folders): the
     * shared links, by share id, and the followed ones. The preferences keep one version, the provider's.
     */
    @Single
    internal fun folderDocumentMerges(): FolderDocumentMerges = FolderDocumentMerges(mapOf(SharedLinksFormat.NAME to SharedLinksMerge, FollowedLinksDocument.FILE_NAME to FollowedLinksDocument.Merge))
}
