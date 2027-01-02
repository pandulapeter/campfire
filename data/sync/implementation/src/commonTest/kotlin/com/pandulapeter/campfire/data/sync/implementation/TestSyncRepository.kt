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

import com.pandulapeter.campfire.data.sync.implementation.preferences.SyncedPreferencesCodec
import com.pandulapeter.campfire.data.sync.implementation.merge.MergedFolderDocument
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexStore
import com.pandulapeter.campfire.data.sync.implementation.connection.LibraryMove
import com.pandulapeter.campfire.data.sync.implementation.connection.LibraryMovedNotes
import com.pandulapeter.campfire.data.sync.implementation.connection.SyncConnectionManager
import com.pandulapeter.campfire.data.sync.implementation.scheduling.SyncLibraryRefresher
import com.pandulapeter.campfire.data.sync.implementation.scheduling.SyncRemoteWatcher
import com.pandulapeter.campfire.data.sync.implementation.scheduling.SyncRunScheduler
import com.pandulapeter.campfire.data.sync.implementation.scheduling.SyncRunner
import com.pandulapeter.campfire.data.sync.implementation.scheduling.SyncRunStep
import com.pandulapeter.campfire.data.sync.implementation.scheduling.SyncRunSteps
import com.pandulapeter.campfire.data.sync.implementation.shared.FakeSharedCopyContents
import com.pandulapeter.campfire.data.sync.implementation.shared.FakeSharedLinksLocalSource
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedCopyStep
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedCopyBuilder
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedCopySync
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksJournal
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksMirror
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksRegistry
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.sync.SyncAccount
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.source.local.api.LibraryChanges
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProviders
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope

/** The account [FakeSyncProvider] is given to say is connected in the repository's tests. */
internal val TEST_ACCOUNT = SyncAccount(
    providerId = SyncProviderId.DROPBOX,
    id = "dbid:1",
    displayName = "Someone",
    email = "someone@example.com",
)

internal val TEST_COMPLETION_PAGE = AuthorizationCompletionPage(title = "", message = "")

/** A redirect that answers [FakeSyncProvider]'s authorization request: its code, and the state it was started with. */
internal const val TEST_REDIRECT = "campfire://sync?code=c&state=state"

/**
 * The repository wired the way `DataSyncModule` wires it, over [provider] and the in-memory fakes, with every launched
 * job on the test's scheduler (see [testEnvironment]). [otherProvider] stands beside it where a test needs a second
 * provider, and [storedProviderId] is the provider the stored credentials name, [provider] unless the test says
 * otherwise. [extraSteps] are run after the shared-copy step, given a way to try the run lock.
 */
internal fun TestScope.syncRepository(
    provider: FakeSyncProvider,
    otherProvider: FakeSyncProvider? = null,
    storedProviderId: suspend () -> SyncProviderId? = { provider.id },
    authenticator: FakeSyncAuthenticator = FakeSyncAuthenticator(),
    pendingAuthorizationStore: FakePendingAuthorizationStore = FakePendingAuthorizationStore(),
    stateLocalSource: FakeSyncIndexLocalSource = FakeSyncIndexLocalSource(),
    libraryFileLocalSource: FakeLibraryFileLocalSource = FakeLibraryFileLocalSource(),
    songRepository: RecordingSongRepository = RecordingSongRepository(),
    setlistRepository: RecordingSetlistRepository = RecordingSetlistRepository(),
    imageRepository: RecordingImageRepository = RecordingImageRepository(),
    recentlyDeletedRepository: FakeRecentlyDeletedRepository = FakeRecentlyDeletedRepository(),
    userPreferencesRepository: FakeUserPreferencesRepository = FakeUserPreferencesRepository(),
    logger: Logger = Logger.Standard,
    connectivityMonitor: FakeConnectivityMonitor = FakeConnectivityMonitor(),
    sharedLinksLocalSource: FakeSharedLinksLocalSource = FakeSharedLinksLocalSource(),
    extraSteps: (runLock: suspend (suspend () -> Unit) -> Unit) -> List<SyncRunStep> = { emptyList() },
): SyncRepositoryImpl {
    val environment = testEnvironment(logger = logger)
    val syncProviders = SyncProviders(listOfNotNull(provider, otherProvider), storedProviderId)
    val stateHolder = SyncStateHolder(logger)
    val indexStore = SyncIndexStore(stateLocalSource, libraryFileLocalSource.createdFiles, environment)
    val folderDocument = MergedFolderDocument(SyncedPreferencesCodec(userPreferencesRepository), libraryFileLocalSource, logger)
    val sharedLinksMirror = SharedLinksMirror(sharedLinksLocalSource, environment)
    val sharedLinksJournal = SharedLinksJournal(sharedLinksLocalSource, environment)
    val sharedLinksRegistry = SharedLinksRegistry(sharedLinksMirror, environment)
    val sharedCopyContents = FakeSharedCopyContents()
    val sharedCopySync = SharedCopySync(
        libraryFileLocalSource = libraryFileLocalSource,
        contents = sharedCopyContents,
        builder = SharedCopyBuilder(libraryFileLocalSource, sharedCopyContents),
        registry = sharedLinksRegistry,
        mirror = sharedLinksMirror,
        journal = sharedLinksJournal,
        logger = logger,
        buildNumber = 1,
    )

    // Late, so that a step a test adds can try the lock of the runner that runs it: a lambda cannot capture a local `val`
    // before its assignment, which the compiler's suggestion would need.
    @Suppress("CAN_BE_VAL_LATEINIT")
    lateinit var runner: SyncRunner
    val libraryMovedNotes = LibraryMovedNotes(stateHolder, indexStore, stateLocalSource, environment)
    val steps = SyncRunSteps(
        all = listOf(libraryMovedNotes, SharedCopyStep(sharedCopySync, sharedLinksRegistry, sharedLinksMirror, sharedLinksJournal, logger)) +
            extraSteps { block -> runner.withRunLock { block() } },
    )
    runner = SyncRunner(
        syncProviders = syncProviders,
        engine = DataSyncModule.syncEngine(
            libraryFileLocalSource = libraryFileLocalSource,
            libraryFileLock = LibraryFileLock(),
            createdFiles = libraryFileLocalSource.createdFiles,
            setlistComparison = NoSetlistComparison,
            userPreferencesRepository = userPreferencesRepository,
            imageRepository = RecordingImageRepository(),
            recentlyDeletedRepository = recentlyDeletedRepository,
            folderDocument = folderDocument,
            logger = logger,
        ),
        folderDocument = folderDocument,
        steps = steps,
        indexStore = indexStore,
        libraryRefresher = SyncLibraryRefresher(LibrarySyncObserver(songRepository, setlistRepository, RecordingStyleRepository(), RecordingSongNotesRepository(), imageRepository), environment),
        stateHolder = stateHolder,
        environment = environment,
    )
    val scheduler = SyncRunScheduler(
        runner = runner,
        stateHolder = stateHolder,
        libraryChanges = LibraryChanges(),
        folderDocument = folderDocument,
        steps = steps,
        connectivityMonitor = connectivityMonitor,
        environment = environment,
    )
    val libraryMove = LibraryMove(syncProviders, libraryMovedNotes, runner, indexStore, stateHolder, stateLocalSource, environment)
    return SyncRepositoryImpl(
        syncProviders = syncProviders,
        stateHolder = stateHolder,
        libraryMove = libraryMove,
        connectionManager = SyncConnectionManager(
            syncProviders = syncProviders,
            authenticator = authenticator,
            pendingAuthorizationStore = pendingAuthorizationStore,
            syncIndexLocalSource = stateLocalSource,
            stateHolder = stateHolder,
            indexStore = indexStore,
            runner = runner,
            scheduler = scheduler,
            steps = steps,
            libraryMove = libraryMove,
            environment = environment,
        ),
        scheduler = scheduler,
        remoteWatcher = SyncRemoteWatcher(
            runner = runner,
            scheduler = scheduler,
            connectivityMonitor = connectivityMonitor,
            folderDocument = folderDocument,
            steps = steps,
            environment = environment,
        ),
    )
}

/** Waits for the state a run reports at its end; a run that never reports is failed by `runTest`'s own timeout. */
internal suspend fun SyncRepositoryImpl.awaitOutcome() = syncState.first {
    it is SyncState.Connected && !it.isSyncing && it.lastOutcome != null
} as SyncState.Connected
