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

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.preferences.MatchMode
import com.pandulapeter.campfire.data.model.preferences.UiMode
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLocalSource
import com.pandulapeter.campfire.data.sync.implementation.preferences.SyncedPreferencesCodec
import com.pandulapeter.campfire.data.sync.implementation.merge.MergedFolderDocument
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexDocument
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexStore
import com.pandulapeter.campfire.data.model.song.EditedSongs
import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.setlist.ParsedSetlist
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.SongCopy
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.SetlistSortingMode
import com.pandulapeter.campfire.data.model.preferences.LabelSortingMode
import com.pandulapeter.campfire.data.model.preferences.SortingMode
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.repository.api.SetlistRepository
import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.data.repository.api.UserPreferencesRepository
import com.pandulapeter.campfire.data.source.local.api.SetlistComparison
import com.pandulapeter.campfire.data.source.local.api.SyncIndexLocalSource
import com.pandulapeter.campfire.data.source.remote.api.ConnectivityMonitor
import com.pandulapeter.campfire.data.source.remote.api.sync.PendingAuthorization
import com.pandulapeter.campfire.data.source.remote.api.sync.PendingAuthorizationStore
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthenticator
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import com.pandulapeter.campfire.data.source.remote.api.sync.model.OAuthRedirectConfiguration
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteAuthorizationRequest
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json

/** Tells no two setlists apart by anything less than their bytes, so a test using it pins the engine without that rule. */
internal object NoSetlistComparison : SetlistComparison {

    override fun isSameApartFromDate(first: ByteArray, second: ByteArray) = false

    override fun withoutDate(bytes: ByteArray): ByteArray? = null

    override fun songFilesNamedBy(bytes: ByteArray) = emptySet<String>()
}

/**
 * Reads a `date:…;` token in a test's text as the day a setlist names, and a `songs:a,b` one as the songs `a.cho` and
 * `b.cho`, so that the engine's handling of them is what is tested rather than the JSON the real comparison reads.
 */
internal object DayBlindSetlistComparison : SetlistComparison {

    private val day = Regex("date:[^;]*;")
    private val songs = Regex("songs:([^;]*)")

    override fun isSameApartFromDate(first: ByteArray, second: ByteArray) =
        first.decodeToString().replace(day, "") == second.decodeToString().replace(day, "")

    override fun withoutDate(bytes: ByteArray) = bytes.decodeToString().replace(day, "").encodeToByteArray()

    override fun songFilesNamedBy(bytes: ByteArray) = songs.find(bytes.decodeToString())?.groupValues?.get(1)
        ?.split(',')?.filter { it.isNotEmpty() }?.mapTo(mutableSetOf()) { "$it.cho" }.orEmpty()
}

/**
 * The two documents sync keeps between runs, held in memory. [onSaveIndex] runs before a write of the index is
 * stored, and [onLoadIndex] before a read of it answers, which is where a test makes either fail by throwing from it. A cancelled caller's write is refused the
 * way the real storage's is, whose writes are a `withContext` and so answer a cancellation on the way in.
 */
internal class FakeSyncIndexLocalSource(
    var index: String? = null,
    var onSaveIndex: (String?) -> Unit = {},
    var onLoadIndex: () -> Unit = {},
) : SyncIndexLocalSource {

    /**
     * The index as a document rather than as text, so that a test asks about a field and not about how the file happens
     * to be formatted: a search for `"isRunInProgress": true` finds nothing once the spacing changes, and every check
     * that it is not there then passes without looking.
     */
    val document get() = index?.let(::decodeSyncIndex)

    override suspend fun loadSyncIndex(): String? {
        onLoadIndex()
        return index
    }

    override suspend fun saveSyncIndex(document: String?) {
        currentCoroutineContext().ensureActive()
        onSaveIndex(document)
        index = document
    }

    var isForgettingOwed = false

    /** Runs before a read of [isForgettingOwed] answers, which is where a test makes it fail. */
    var onIsForgettingOwed: () -> Unit = {}

    /** Runs before a write of [isForgettingOwed] is stored, which is where a test records or fails it. */
    var onSetForgettingOwed: (Boolean) -> Unit = {}

    override suspend fun isForgettingCredentialsOwed(): Boolean {
        onIsForgettingOwed()
        return isForgettingOwed
    }

    override suspend fun setForgettingCredentialsOwed(isOwed: Boolean) {
        onSetForgettingOwed(isOwed)
        isForgettingOwed = isOwed
    }

    var isArrivingFromMove = false

    override suspend fun isArrivingFromMove() = isArrivingFromMove

    override suspend fun setArrivingFromMove(isArriving: Boolean) {
        isArrivingFromMove = isArriving
    }

    var leftMoveNotes = emptyList<String>()

    override suspend fun leftMoveNotes() = leftMoveNotes

    override suspend fun setLeftMoveNotes(ids: List<String>) {
        leftMoveNotes = ids
    }
}

/**
 * A platform whose consent page answers with [outcome] every time. Without an outcome, being asked for consent at all
 * is a mistake of the test. [onAuthorize] runs before the page answers, which is where a test keeps the user on it.
 * [pendingRedirect] is the consent page's answer that reached an app which was not running - the web's ordinary
 * case - handed over once, the way a platform consumes it. [preparedRedirects] and [authorizedRedirects] are the
 * redirects the platform was handed, in order, which is how a test sees whose redirect a consent page was opened with.
 */
internal class FakeSyncAuthenticator(
    private val outcome: SyncAuthenticator.AuthorizationOutcome? = null,
    private val onAuthorize: suspend () -> Unit = {},
    private var pendingRedirect: String? = null,
) : SyncAuthenticator {

    val preparedRedirects = mutableListOf<OAuthRedirectConfiguration>()

    val authorizedRedirects = mutableListOf<OAuthRedirectConfiguration>()

    override suspend fun prepareRedirectUri(redirect: OAuthRedirectConfiguration): String? {
        preparedRedirects += redirect
        return null
    }

    override suspend fun authorize(
        authorizationUrl: String,
        redirect: OAuthRedirectConfiguration,
        completionPage: AuthorizationCompletionPage,
    ): SyncAuthenticator.AuthorizationOutcome {
        authorizedRedirects += redirect
        onAuthorize()
        return outcome ?: throw UnsupportedOperationException()
    }

    /** The scopes every native sign-in asked for, in order. */
    val nativeRequests = mutableListOf<List<String>>()

    override suspend fun authorizeNatively(scopes: List<String>): SyncAuthenticator.AuthorizationOutcome {
        nativeRequests += scopes
        onAuthorize()
        return outcome ?: throw UnsupportedOperationException()
    }

    override suspend fun consumePendingRedirect() = pendingRedirect.also { pendingRedirect = null }
}

/**
 * The authorization that was started and not finished, held in memory. [onWrite] runs before every save and clear,
 * which is where a test makes the storage refuse them.
 */
internal class FakePendingAuthorizationStore : PendingAuthorizationStore {

    var pending: PendingAuthorization? = null
    var onWrite: () -> Unit = {}

    override suspend fun savePendingAuthorization(providerId: SyncProviderId, request: RemoteAuthorizationRequest, isReconnect: Boolean) {
        onWrite()
        pending = PendingAuthorization(
            providerId = providerId,
            state = request.state,
            verifier = request.verifier,
            redirectUri = request.redirectUri,
            isReconnect = isReconnect,
        )
    }

    override suspend fun loadPendingAuthorization() = pending

    override suspend fun clearPendingAuthorization() {
        onWrite()
        pending = null
    }
}

/**
 * Stands in for the song list that sync tells to read the library again, and records what it was told: how many whole
 * rescans, and which files it was asked to refresh. [onRescan] runs on every rescan, which is where a test sees what the
 * library held at that moment. The list has been read unless a test says otherwise through [songs], and
 * [onLoadIfNeeded] is where it finishes a read it left going.
 */
internal class RecordingSongRepository(
    private val onRescan: () -> Unit = {},
    override val songs: MutableStateFlow<DataState<List<Song>>> = MutableStateFlow(DataState.Idle(emptyList())),
    private val onLoadIfNeeded: suspend () -> Unit = {},
    private val onRefresh: suspend (Set<String>) -> Unit = {},
) : SongRepository {

    var rescanCount = 0
    val refreshed = mutableListOf<String>()

    override suspend fun loadSongsIfNeeded(): List<Song>? {
        onLoadIfNeeded()
        return songs.value.data
    }

    override suspend fun loadSongFileSizes(): Map<String, Long> = throw UnsupportedOperationException()

    override suspend fun rescan() {
        rescanCount++
        onRescan()
    }

    override suspend fun refresh(fileNames: Set<String>) {
        onRefresh(fileNames)
        refreshed += fileNames
    }

    override suspend fun adoptImported(songs: Collection<Song>) = throw UnsupportedOperationException()

    override suspend fun saveSong(content: SongContent, expectedText: String): Boolean = throw UnsupportedOperationException()

    override suspend fun saveEditedSong(content: SongContent, startingTextHash: String?): String? = throw UnsupportedOperationException()

    override suspend fun createSong(title: String, artist: String, text: String): Song = throw UnsupportedOperationException()

    override fun importFileName(fallbackTitle: String, text: String): String = throw UnsupportedOperationException()

    override suspend fun noteImporting(fileNames: Collection<String>): Unit = throw UnsupportedOperationException()

    override suspend fun confirmRestored(fileName: String, text: String): Boolean = throw UnsupportedOperationException()

    override suspend fun importSong(fileName: String, text: String, shouldReplace: Boolean, takenNames: Set<String>?): Song =
        throw UnsupportedOperationException()

    override suspend fun copySongToItsName(song: Song): SongCopy? = throw UnsupportedOperationException()

    override suspend fun finishSongRename(fileName: String, copy: SongCopy, shouldKeepOldFile: Boolean): Unit = throw UnsupportedOperationException()

    override suspend fun deleteSong(fileName: String, onBeforeDeletion: suspend (text: String) -> Unit) = throw UnsupportedOperationException()
    override suspend fun deleteAllSongs(): Unit = throw UnsupportedOperationException()

    override suspend fun editSongs(fileNames: Collection<String>, edit: (text: String) -> String): EditedSongs =
        throw UnsupportedOperationException()
}

/** Campfire's folder document over [preferences] and [library], as `DataSyncModule.folderDocument` builds it. */
internal fun preferencesDocument(
    library: LibraryFileLocalSource,
    preferences: UserPreferencesRepository = FakeUserPreferencesRepository(),
) = MergedFolderDocument(codec = SyncedPreferencesCodec(preferences), libraryFileLocalSource = library, logger = Logger.Standard)

/**
 * Stands in for the setlist list that sync tells to read the library again, and records what it was told: how many whole
 * rescans, and which files it was asked to refresh.
 */
internal class RecordingSetlistRepository : SetlistRepository {

    var rescanCount = 0
    val refreshed = mutableListOf<String>()

    override val setlists: Flow<DataState<List<Setlist>>> = MutableStateFlow(DataState.Idle(emptyList()))

    override suspend fun loadSetlistsIfNeeded(): List<Setlist>? = throw UnsupportedOperationException()

    override suspend fun loadSetlistsNaming(songFileName: String): List<Setlist> = throw UnsupportedOperationException()

    override suspend fun rescan() {
        rescanCount++
    }

    override suspend fun refresh(fileNames: Set<String>) {
        refreshed += fileNames
    }

    override suspend fun adoptImported(setlists: Collection<Setlist>) = throw UnsupportedOperationException()

    override suspend fun createSetlist(title: String, description: String, date: LocalDate, isCountdownShown: Boolean): Setlist =
        throw UnsupportedOperationException()

    override suspend fun saveSetlist(setlist: Setlist): Unit = throw UnsupportedOperationException()

    override suspend fun updateSetlist(fileName: String, transform: (Setlist) -> Setlist): Setlist? =
        throw UnsupportedOperationException()

    override suspend fun renameSetlist(
        fileName: String,
        title: String,
        description: String,
        date: LocalDate,
        isCountdownShown: Boolean,
        onBeforeDeletion: suspend (newFileName: String) -> Unit,
    ): Setlist? =
        throw UnsupportedOperationException()

    override suspend fun parseSetlist(document: String): ParsedSetlist? = throw UnsupportedOperationException()

    override suspend fun importSetlist(setlist: Setlist, shouldReplace: Boolean): Setlist = throw UnsupportedOperationException()

    override suspend fun loadSetlistFileSizes(): Map<String, Long> = throw UnsupportedOperationException()

    override suspend fun confirmRestored(fileName: String, document: String): Boolean = throw UnsupportedOperationException()

    override suspend fun loadSetlistDocument(fileName: String): String? = throw UnsupportedOperationException()

    override suspend fun deleteSetlist(fileName: String, onBeforeDeletion: suspend (Setlist) -> Unit) = throw UnsupportedOperationException()
    override suspend fun deleteAllSetlists(): Unit = throw UnsupportedOperationException()
}

/** The preferences held in memory, already read, as the app has them by the time a run starts. */
internal class FakeUserPreferencesRepository(
    preferences: UserPreferences = defaultUserPreferences(),
) : UserPreferencesRepository {

    private val state = MutableStateFlow<DataState<UserPreferences>>(DataState.Idle(preferences))

    override val userPreferences: Flow<DataState<UserPreferences>> = state

    val current get() = state.value.data!!

    override suspend fun loadUserPreferencesIfNeeded() = state.value.data

    override suspend fun updateUserPreferences(transform: (UserPreferences) -> UserPreferences) {
        state.value = DataState.Idle(transform(current))
    }

    override suspend fun ensureStored() = true
}

internal fun defaultUserPreferences(
    transpositions: Map<String, Int> = emptyMap(),
    tempos: Map<String, Int> = emptyMap(),
    capos: Map<String, Int> = emptyMap(),
) = UserPreferences(
    isPerformanceModeEnabled = false,
    shouldShowArchivedSetlists = false,
    areChordsEnabled = true,
    areSetlistsEnabled = true,
    isMetronomeEnabled = true,
    fontScale = UserPreferences.DEFAULT_FONT_SCALE,
    sortingMode = SortingMode.BY_TITLE,
    setlistSortingMode = SetlistSortingMode.BY_DATE,
    uiMode = UiMode.SYSTEM_DEFAULT,
    themeColor = UserPreferences.ThemeColor.CAMPFIRE,
    isAppIconThemed = true,
    isCoverArtEnabled = true,
    shouldNumberSections = true,
    language = AppLanguage.SYSTEM_DEFAULT,
    chordSpelling = UserPreferences.ChordSpelling.Default,
    transpositions = transpositions,
    tempos = tempos,
    capos = capos,
    foldedSections = emptyMap(),
    tagMatchMode = MatchMode.ANY,
    languageMatchMode = MatchMode.ANY,
    tagSortingMode = LabelSortingMode.BY_USAGE,
    languageSortingMode = LabelSortingMode.BY_USAGE,
)

/**
 * `sync-index.json` as [SyncIndexStore] writes it, for a test that starts from an index on disk. Strict where the store
 * is lenient when the test reads one back, so that a field the document no longer has fails the test rather than
 * being skipped.
 */
private val syncIndexJson = Json {
    prettyPrint = true
    encodeDefaults = true
}

internal fun SyncIndexDocument.encoded() = syncIndexJson.encodeToString(this)

internal fun decodeSyncIndex(text: String) = syncIndexJson.decodeFromString<SyncIndexDocument>(text)

/** A device whose connection comes back when a test says so, with [reconnect]. */
internal class FakeConnectivityMonitor : ConnectivityMonitor {

    private val events = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override val reconnections: Flow<Unit> = events

    fun reconnect() {
        events.tryEmit(Unit)
    }
}

/** Counts the runs by their opening index write, the one that marks a run as going in an index that said none was. */
internal class RunCounter {
    var count = 0
        private set
    private var isRunning = false

    fun onSaveIndex(document: String?) {
        val isMarkedAsRunning = document?.let(::decodeSyncIndex)?.isRunInProgress == true
        if (isMarkedAsRunning && !isRunning) count++
        isRunning = isMarkedAsRunning
    }
}
