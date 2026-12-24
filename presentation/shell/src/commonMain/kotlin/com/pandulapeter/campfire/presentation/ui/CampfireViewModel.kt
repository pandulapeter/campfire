/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.audience.isAudienceScreenOffered
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.firstRun.FirstRunController
import com.pandulapeter.campfire.presentation.ui.firstRun.isFirstLaunchAsync
import com.pandulapeter.campfire.presentation.ui.share.ShareLinkUseCases
import com.pandulapeter.campfire.presentation.ui.spreadTheWord.SpreadTheWordController
import com.pandulapeter.campfire.presentation.ui.launch.LaunchState
import com.pandulapeter.campfire.presentation.ui.fontScale.FontScaleController
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.domain.api.library.SongFilter
import com.pandulapeter.campfire.domain.api.sync.CancelSynchronizationUseCase
import com.pandulapeter.campfire.domain.api.catalogue.ClearCoverArtCacheUseCase
import com.pandulapeter.campfire.domain.api.setlists.CreateSetlistUseCase
import com.pandulapeter.campfire.domain.api.songs.CreateSongUseCase
import com.pandulapeter.campfire.domain.api.library.DeleteLibraryUseCase
import com.pandulapeter.campfire.presentation.ui.state.deletion.DeletionUseCases
import com.pandulapeter.campfire.presentation.ui.state.songs.SongDeletionController
import com.pandulapeter.campfire.presentation.ui.state.deletion.RecentlyDeletedController
import com.pandulapeter.campfire.domain.api.songs.DuplicateSongUseCase
import com.pandulapeter.campfire.domain.api.setlists.EditSetlistUseCase
import com.pandulapeter.campfire.domain.api.songs.EditSongsUseCase
import com.pandulapeter.campfire.domain.api.catalogue.GetCoverArtCacheSizeUseCase
import com.pandulapeter.campfire.domain.api.songs.GetSongContentUseCase
import com.pandulapeter.campfire.domain.api.sync.GetSyncProvidersUseCase
import com.pandulapeter.campfire.domain.api.sync.GetSyncStateUseCase
import com.pandulapeter.campfire.domain.api.preferences.GetUserPreferencesUseCase
import com.pandulapeter.campfire.domain.api.library.IsFirstRunUseCase
import com.pandulapeter.campfire.domain.api.catalogue.LoadSongCreditsUseCase
import com.pandulapeter.campfire.domain.api.text.NormalizeSearchTextUseCase
import com.pandulapeter.campfire.domain.api.songs.RenameSongFileUseCase
import com.pandulapeter.campfire.domain.api.setlists.SaveSetlistUseCase
import com.pandulapeter.campfire.domain.api.songs.SaveSongContentUseCase
import com.pandulapeter.campfire.domain.api.catalogue.SearchCoverArtUseCase
import com.pandulapeter.campfire.domain.api.catalogue.SearchSongDetailsUseCase
import com.pandulapeter.campfire.domain.api.songs.SetChordProTagUseCase
import com.pandulapeter.campfire.domain.api.sync.StartScheduledSynchronizationUseCase
import com.pandulapeter.campfire.domain.api.sync.SynchronizeLibraryUseCase
import com.pandulapeter.campfire.domain.api.sync.SynchronizeOnReturnUseCase
import com.pandulapeter.campfire.domain.api.sync.WatchRemoteChangesUseCase
import com.pandulapeter.campfire.domain.api.setlists.UpdateSetlistUseCase
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.presentation.ui.state.following.FollowedLinksController
import com.pandulapeter.campfire.presentation.ui.state.following.FollowedLinksUseCases
import com.pandulapeter.campfire.presentation.ui.state.following.SharedLinkFollowing
import com.pandulapeter.campfire.presentation.ui.tuner.TunerController
import com.pandulapeter.campfire.tuner.api.Tuner
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverrides
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.metronome.soundLifetimeOf
import com.pandulapeter.campfire.presentation.ui.dialogs.SavedDialogRestorer
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.FeatureSwitches
import com.pandulapeter.campfire.presentation.ui.platform.requestLibraryPersistence
import com.pandulapeter.campfire.presentation.ui.share.ShareLinkController
import com.pandulapeter.campfire.presentation.ui.sync.SyncConsentOrigins
import com.pandulapeter.campfire.presentation.ui.sync.offerPreferenceSync
import com.pandulapeter.campfire.presentation.ui.sync.showSyncConsentAnswer
import com.pandulapeter.campfire.presentation.ui.sync.syncConsentOriginOf
import com.pandulapeter.campfire.presentation.ui.screens.export.ExportController
import com.pandulapeter.campfire.presentation.ui.screens.export.onBeforeDialogChange
import com.pandulapeter.campfire.presentation.ui.screens.export.ExportUseCases
import com.pandulapeter.campfire.presentation.ui.navigation.onboardingSteps
import com.pandulapeter.campfire.presentation.ui.state.logBreadcrumbs
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorNotation
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorSession
import com.pandulapeter.campfire.presentation.ui.state.AppExitController
import com.pandulapeter.campfire.presentation.ui.state.online.CoverArtSearchController
import com.pandulapeter.campfire.presentation.ui.state.online.SongDetailsLookupController
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportController
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportReportState
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportWork
import com.pandulapeter.campfire.presentation.ui.state.importing.PastedSongController
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import com.pandulapeter.campfire.presentation.ui.state.LibraryUseCases
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.state.ModeEndings
import com.pandulapeter.campfire.presentation.ui.state.PendingWrites
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore
import com.pandulapeter.campfire.presentation.ui.screens.songs.SelectionEditing
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore.Companion.SONG_FILTER_KEY
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore.SavedSongFilter
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistsController
import com.pandulapeter.campfire.presentation.ui.state.songs.randomPicksDraw
import com.pandulapeter.campfire.presentation.ui.state.songs.SongListState
import com.pandulapeter.campfire.presentation.ui.state.songText.SongMetadataEditing
import com.pandulapeter.campfire.presentation.ui.state.songs.SongFilesController
import com.pandulapeter.campfire.presentation.ui.state.songs.SongPickerState
import com.pandulapeter.campfire.presentation.ui.state.songs.SongSelection
import com.pandulapeter.campfire.presentation.ui.state.songText.InferredSongKeys
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextUseCases
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorUseCases
import com.pandulapeter.campfire.presentation.ui.pictures.LibrarySongImages
import com.pandulapeter.campfire.presentation.ui.pictures.PictureWork
import com.pandulapeter.campfire.presentation.ui.pictures.loadSizesOf
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsModelCache
import com.pandulapeter.campfire.presentation.ui.chords.ChordToolStates
import com.pandulapeter.campfire.presentation.ui.rendering.inferredKeyOfText
import kotlinx.coroutines.Dispatchers
import com.pandulapeter.campfire.presentation.ui.sync.SyncConnectionUseCases
import com.pandulapeter.campfire.presentation.ui.sync.SyncController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class CampfireViewModel(
    libraryUseCases: LibraryUseCases,
    getUserPreferences: GetUserPreferencesUseCase,
    getSyncState: GetSyncStateUseCase,
    getSyncProviders: GetSyncProvidersUseCase,
    isFirstRun: IsFirstRunUseCase,
    private val getSongContent: GetSongContentUseCase,
    editorUseCases: EditorUseCases,
    createSong: CreateSongUseCase,
    duplicateSong: DuplicateSongUseCase,
    editSongs: EditSongsUseCase,
    deletionUseCases: DeletionUseCases,
    private val deleteLibrary: DeleteLibraryUseCase,
    importWork: ImportWork,
    exportUseCases: ExportUseCases,
    songTextUseCases: SongTextUseCases,
    private val createSetlist: CreateSetlistUseCase,
    private val saveSetlist: SaveSetlistUseCase,
    private val editSetlist: EditSetlistUseCase,
    private val updateSetlist: UpdateSetlistUseCase,
    renameSongFile: RenameSongFileUseCase,
    saveSongContent: SaveSongContentUseCase,
    private val updateUserPreferences: UpdateUserPreferencesUseCase,
    private val setChordProTag: SetChordProTagUseCase,
    syncConnectionUseCases: SyncConnectionUseCases,
    cancelSynchronization: CancelSynchronizationUseCase,
    synchronizeLibrary: SynchronizeLibraryUseCase,
    synchronizeOnReturn: SynchronizeOnReturnUseCase,
    watchRemoteChanges: WatchRemoteChangesUseCase,
    startScheduledSynchronization: StartScheduledSynchronizationUseCase,
    private val normalizeSearchText: NormalizeSearchTextUseCase,
    searchCoverArt: SearchCoverArtUseCase,
    getCoverArtCacheSize: GetCoverArtCacheSizeUseCase,
    clearCoverArtCache: ClearCoverArtCacheUseCase,
    searchSongDetails: SearchSongDetailsUseCase,
    loadSongCredits: LoadSongCreditsUseCase,
    shareLinkUseCases: ShareLinkUseCases,
    followedLinksUseCases: FollowedLinksUseCases,
    /** What the screens draw a song, a key and a search with, see [SongRenderer]. */
    internal val songRenderer: SongRenderer,
    private val metronome: Metronome,
    private val tuner: Tuner,
    /** What survives the system killing the process while the app is in the background, see [SavedStateStore]. */
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val savedStateStore: SavedStateStore = SavedStateStore(savedStateHandle, viewModelScope)

    /** Read by holders built before the snackbar's own members, so built first; it starts nothing. */
    internal val messageSink: MessageSink = MessageSink(viewModelScope)

    /** Every value waiting for its debounce, which the holders make theirs through it; built before them. */
    internal val pendingWrites = PendingWrites(viewModelScope, PendingWrites.DELAY_MILLIS, updateUserPreferences::invoke)

    /**
     * The tags and languages the song list is narrowed to. Held here and in [savedStateStore] only, so it lasts exactly as
     * long as the app does - a process killed in the background and restored is still the same run of the app as far as
     * the user can tell: a filter is a question asked of the library for the moment, and one that came back on the next
     * launch would read as songs having gone missing. Declared before [libraryState.screenData], which is built from it.
     */
    private val _songFilter = MutableStateFlow(
        savedStateStore.restore<SavedSongFilter>(SONG_FILTER_KEY)
            ?.let { SongFilter(selectedTags = it.selectedTags.toSet(), selectedLanguages = it.selectedLanguages.toSet()) }
            ?: SongFilter()
    )

    internal val randomPicksDraw = randomPicksDraw(savedStateStore)

    internal val libraryState: LibraryState = LibraryState(
        scope = viewModelScope,
        useCases = libraryUseCases,
        songFilter = _songFilter,
        normalizeSearchText = normalizeSearchText,
        libraryFileSizes = songTextUseCases.getLibraryFileSizes(),
    )

    /** Built before the dialog host and the navigator, whose listeners it is; its lambdas run only on a change. */
    private val modeEndings = ModeEndings(
        endSetlistReordering = { setlistsController.reorderingSetlistFileName = null },
        endSongSelection = { songSelection.end() },
    )

    /** Built before the dialog host and the navigator, as [modeEndings] is. */
    private val soundLifetime = soundLifetimeOf(
        metronomeController = { metronomeController },
        stopTuner = { tunerController.stopTuner() },
        dismissTunerSheet = { dialogHost.dismissWithDialogsOver(DialogType.Tuner) },
    )

    internal val dialogHost: DialogHost = DialogHost(viewModelScope).apply {
        addBeforeDialogChange { _, dialogType -> modeEndings.onBeforeDialogChange(dialogType) }
        addBeforeDialogChange { _, dialogType -> appExitController.onBeforeDialogChange(dialogType) }
        addBeforeDialogChange { previousDialog, dialogType ->
            exportController.onBeforeDialogChange(previousDialog, dialogType, forgetShareCreation = shareLinkController::forgetCreation)
        }
        addBeforeDialogChange(soundLifetime::onBeforeDialogChange)
    }

    internal val navigator: Navigator = Navigator(
        savedStateStore = savedStateStore,
        dialogHost = dialogHost,
        songsSearch = { songListState.songsSearch },
        setlistsSearch = { setlistsController.setlistsSearch },
        importReportSearch = { importReportState.search },
        chordLibrary = { chordTools.chords },
        scaleLibrary = { chordTools.scales },
        // The view model's copy of the preferences, which is what the onboarding's pages draw their dots from.
        onboardingSteps = { onboardingSteps(userPreferences.value) },
        topLevelDestinations = { preferencesController.topLevelDestinations.value },
        userPreferences = { preferencesController.userPreferencesState.value.data },
        hasUnsavedEditorText = { editorSession.hasUnsavedEditorText() },
        unsavedChangesQuestion = { top -> DialogType.UnsavedChanges.takeIf { top is CampfireDestination.SongEditor && editorSession.hasUnsavedEditorText() } },
        isSetlistReordering = { setlistsController.isSetlistReordering },
        endSetlistReordering = { setlistsController.reorderingSetlistFileName = null },
        isSongSelecting = { songSelection.isSongSelecting },
        endSongSelection = { songSelection.end() },
        onTransitionEnded = {
            songTextStore.pruneSongTexts()
            followedLinksController.onTransitionEnded()
            spreadTheWordController.onTransitionEnded()
        },
    ).apply {
        addOnBackStackChanged { _, stack -> modeEndings.onBackStackChanged(stack) }
        addOnBackStackChanged(soundLifetime::onBackStackChanged)
        addOnBackStackChanged { previousTop, stack ->
            // Another tab left for the songs opens them; anything closed over them returns to the list as it was left.
            if (stack.lastOrNull() == CampfireDestination.Songs && previousTop is CampfireDestination.TopLevel && previousTop != CampfireDestination.Songs) {
                randomPicksDraw.catchUp()
            }
        }
        addOnBackStackChanged { previousTop, _ -> editorSession.onBackStackChanged(previousTop) }
        addOnBackStackChanged { _, stack -> metronomeController.onBackStackChanged(stack) }
        addOnBackStackChanged { _, _ -> importController.onBackStackChanged() }
        addOnBackStackChanged { _, _ -> followedLinksController.onBackStackChanged() }
    }

    internal val chordTools = ChordToolStates()

    internal val fontScaleController: FontScaleController = FontScaleController(viewModelScope, navigator.backStack, dialogHost, pendingWrites)

    /** See [FontScaleController.magnifyByTouchpad]. */
    fun magnifyByTouchpad(factor: Float) = fontScaleController.magnifyByTouchpad(factor)

    internal val preferencesController: PreferencesController = PreferencesController(
        scope = viewModelScope,
        getUserPreferences = getUserPreferences,
        updateUserPreferences = updateUserPreferences,
        requestPersistence = ::requestLibraryPersistence,
    )

    /** See [PreferencesController.userPreferences]. */
    val userPreferences: StateFlow<UserPreferences?> get() = preferencesController.userPreferences

    /** What the audience screen shows and where, read by the platforms' shells, which draw it. */
    val audienceController: AudienceController = AudienceController(viewModelScope, userPreferences.map { it.isAudienceScreenOffered }, messageSink)

    internal val shareLinkController: ShareLinkController = ShareLinkController(
        scope = viewModelScope,
        messageSink = messageSink,
        useCases = shareLinkUseCases,
    )

    private val syncConsentOrigins: SyncConsentOrigins = SyncConsentOrigins(savedStateStore)

    internal val syncController: SyncController = SyncController(
        scope = viewModelScope,
        messageSink = messageSink,
        getSyncState = getSyncState,
        getSyncProviders = getSyncProviders,
        connectionUseCases = syncConnectionUseCases,
        synchronizeLibrary = synchronizeLibrary,
        synchronizeOnReturn = synchronizeOnReturn,
        watchRemoteChanges = watchRemoteChanges,
        cancelSynchronization = cancelSynchronization,
        userPreferences = preferencesController.userPreferences,
        offerPreferenceSync = { dialogHost.offerPreferenceSync(navigator.backStack.lastOrNull()) },
    )
    internal val songImages = LibrarySongImages(viewModelScope, songTextUseCases.getImageSize::invoke, songTextUseCases.getImage::invoke, songTextUseCases.getImageChanges(), songTextUseCases.readImageSize::invoke, songTextUseCases.getStagedImage::invoke)

    internal val pictureWork = PictureWork()

    internal val songLyricsModels = SongLyricsModelCache()

    internal val songTextStore: SongTextStore = SongTextStore(
        scope = viewModelScope,
        backStack = navigator.backStack,
        editorDraftFileName = { editorSession.editorDraft.value?.fileName },
        messageSink = messageSink,
        getSongContent = getSongContent,
        saveSongContent = saveSongContent,
        getSongContentInvalidations = songTextUseCases.getSongContentInvalidations,
        inferredKeys = InferredSongKeys(inferKey = songRenderer::inferredKeyOfText, dispatcher = Dispatchers.Default),
        readImageSizes = songImages::loadSizesOf,
        imageAdding = songTextUseCases.imageAdding(pictureWork, savedStateStore, messageSink),
        addOnBackStackChanged = navigator::addOnBackStackChanged,
        currentSongFileName = navigator::currentSongFileName,
    )

    internal val songMetadataEditing: SongMetadataEditing = SongMetadataEditing(
        dialogHost = dialogHost,
        messageSink = messageSink,
        songTextStore = songTextStore,
        songRenderer = songRenderer,
        editorNotation = { editorSession.editorNotation },
        retainedEditorField = { editorSession.retainedEditorField(it) },
        editorDraft = { editorSession.editorDraft.value },
        emitEditorTextEdit = { editorSession.requests.ask(it) },
        setChordProTag = setChordProTag,
    )

    internal val songAttachmentEditing = songTextUseCases.attachments(viewModelScope, messageSink, pictureWork, songTextStore, songMetadataEditing, savedStateStore, dialogHost.openDialogs)

    internal val selectionEditing: SelectionEditing = SelectionEditing(
        scope = viewModelScope,
        messageSink = messageSink,
        editSongs = editSongs,
        setChordProTag = setChordProTag,
    )

    internal val editorSession: EditorSession = EditorSession(
        scope = viewModelScope,
        dialogHost = dialogHost,
        messageSink = messageSink,
        songTextStore = songTextStore,
        songRenderer = songRenderer,
        backStack = navigator.backStack,
        notation = EditorNotation(navigator.backStack, savedStateStore) { preferencesController.userPreferencesState.value.data },
        arePreferencesLoaded = preferencesController.arePreferencesLoaded,
        useCases = editorUseCases,
        images = editorUseCases.imagesFor(scope = viewModelScope, messageSink = messageSink, pictureWork = pictureWork),
        updateBackStack = { navigator.updateBackStack(update = it) },
        isSongShownOnTop = navigator::isSongShownOnTop,
        popBackStack = { navigator.popBackStack() },
        takePendingExit = { appExitController.takePendingExit() },
        requestExit = { onExit, onCancelled -> requestExit(onExit = onExit, onCancelled = onCancelled) },
        followNewSongCreated = navigator::followNewSongCreated,
    )

    internal val overrides: PlayingOverrides = PlayingOverrides(
        scope = viewModelScope,
        userPreferences = userPreferences,
        setlists = libraryState.knownSetlists,
        songsByFileName = libraryState.songsByFileName,
        songFiles = songTextStore,
        updateUserPreferences = updateUserPreferences,
        updateSetlist = { fileName, transform -> updateSetlist(fileName, transform) },
        messageSink = messageSink,
        pendingWrites = pendingWrites,
    )

    internal val metronomeController: MetronomeController = MetronomeController(
        scope = viewModelScope,
        metronome = metronome,
        backStack = navigator.backStack,
        currentSongFileName = { navigator.currentSongFileName(it) },
        dialogHost = dialogHost,
        userPreferences = userPreferences,
        tempos = overrides.tempos,
        songsByFileName = libraryState.songsByFileName,
        songsBeingRenamed = songTextStore.songsBeingRenamed,
        messageSink = messageSink,
        useCases = MetronomeController.UseCases(updateUserPreferences, libraryUseCases.getBackingDraft, libraryUseCases.saveBackingDraft),
        pendingWrites = pendingWrites,
    )

    internal val backingStyles: BackingStyles = BackingStyles(
        scope = viewModelScope,
        session = metronomeController.backingSession,
        songs = libraryState.songsByFileName,
        useCases = libraryUseCases,
        messageSink = messageSink,
        openSong = navigator::openSong,
        normalizeForSearch = songRenderer::normalizeForSearch,
        isLibraryReadOnly = preferencesController.isPerformanceModeEnabled,
    )

    internal val songPickerState: SongPickerState = SongPickerState(
        scope = viewModelScope,
        savedStateStore = savedStateStore,
        indexedSongs = libraryState.indexedSongs,
        screenData = libraryState.screenData,
    )

    internal val coverArtSearchController: CoverArtSearchController = CoverArtSearchController(
        scope = viewModelScope,
        searchCoverArt = searchCoverArt,
        getCoverArtCacheSize = getCoverArtCacheSize,
        clearCoverArtCache = clearCoverArtCache,
        songTextOf = { songMetadataEditing.songTextOf(it) },
        dialogHost = dialogHost,
    )

    internal val songDetailsLookupController: SongDetailsLookupController = SongDetailsLookupController(
        scope = viewModelScope,
        searchSongDetails = searchSongDetails,
        loadSongCredits = loadSongCredits,
        dialogHost = dialogHost,
    )

    internal val importReportState: ImportReportState = ImportReportState(
        scope = viewModelScope,
        dialogHost = dialogHost,
        backStack = navigator.backStack,
        updateBackStack = { navigator.updateBackStack(update = it) },
        songTexts = songTextStore.songTexts,
        editorDraft = editorSession.editorDraft,
        hasUnsavedEditorText = { editorSession.hasUnsavedEditorText() },
    )

    internal val importController: ImportController = ImportController(
        scope = viewModelScope,
        dialogHost = dialogHost,
        messageSink = messageSink,
        backStack = navigator.backStack,
        reportState = importReportState,
        openLibraryItem = { openLibraryItem(it) },
        loadSongText = { songTextStore.loadSongContent(it).join() },
        openNewSongEditor = { song, suggestion -> editorSession.openNewSongEditor(song, suggestion) },
        areSongsEnabled = { preferencesController.areSongsEnabled.value },
        songLookup = libraryState.songLookup,
        launchFileTransfer = { exportController.launchFileTransfer(it) },
        isLeaving = { isLeaving },
        work = importWork,
        deleteLibrary = deleteLibrary,
    )

    internal val followedLinksController: FollowedLinksController = followedLinksController(followedLinksUseCases)

    internal val sharedLinkFollowing: SharedLinkFollowing = sharedLinkFollowing(followedLinksUseCases, importWork.useCases)

    internal val pastedSongController: PastedSongController = PastedSongController(
        scope = viewModelScope,
        messageSink = messageSink,
        dialogHost = dialogHost,
        backStack = navigator.backStack,
        isPerformanceModeEnabled = preferencesController.isPerformanceModeEnabled,
        enqueueImport = importController::enqueueImport,
        importSharedLink = sharedLinkFollowing::open,
        canLoadPages = { importWork.useCases.canLoadPages() },
        isPageLoadingEnabled = { preferencesController.userPreferences.value?.isPageLinkLoadingEnabled != false },
    )

    internal val songFilesController: SongFilesController = SongFilesController(
        messageSink = messageSink,
        songTextStore = songTextStore,
        showDialog = { dialogHost.showDialog(it) },
        duplicateSongDialog = songMetadataEditing::duplicateSongDialog,
        openEditor = { fileName, shouldStartInsideFirstSection -> editorSession.openEditor(fileName, shouldStartInsideFirstSection) },
        followPlayingRename = { from, to -> metronomeController.followSongRename(from, to); overrides.followSongRename(from, to) },
        followScreensRename = navigator::followSongRename,
        awaitInLibrary = { fileName -> libraryState.songsByFileName.first { fileName in it } },
        followReportedFileNames = importReportState::followReportedFileNames,
        getSongContent = getSongContent,
        createSongFile = createSong,
        duplicateSongFile = duplicateSong,
        renameSongFile = renameSongFile,
    )
    internal val songDeletionController: SongDeletionController = songDeletionController(deletionUseCases.songs)
    internal val recentlyDeletedController = RecentlyDeletedController(viewModelScope, messageSink, deletionUseCases.recentlyDeleted)

    internal val savedDialogRestorer: SavedDialogRestorer = SavedDialogRestorer(
        scope = viewModelScope,
        savedStateStore = savedStateStore,
        dialogHost = dialogHost,
        backStack = navigator.backStack,
        songLookup = libraryState.songLookup,
        setlists = libraryState.setlists,
        editorDraft = editorSession.editorDraft,
        songTexts = songTextStore.songTexts,
        loadSongContent = { songTextStore.loadSongContent(it) },
        duplicateSongDialogOf = { songFilesController.duplicateSongDialogOf(it) },
        showSavedSongEdit = songMetadataEditing::showSavedSongEdit,
    )

    internal val songListState: SongListState = SongListState(
        scope = viewModelScope,
        savedStateStore = savedStateStore,
        mutableSongFilter = _songFilter,
        screenData = libraryState.screenData,
        indexedSongs = libraryState.indexedSongs,
        tags = libraryState.tags,
        languages = libraryState.languages,
        isImporting = importController.isImporting,
        lyricsSearch = libraryState.lyricsSearch,
        changeUserPreferences = { preferencesController.changeUserPreferences(it) },
        userPreferences = preferencesController.userPreferences,
        randomPicksSeed = randomPicksDraw.seed,
    )

    internal val songSelection = SongSelection(viewModelScope, navigator.backStack, libraryState.screenData, songListState.songGroups)

    internal val setlistsController: SetlistsController = SetlistsController(
        scope = viewModelScope,
        savedStateStore = savedStateStore,
        backStack = navigator.backStack,
        userPreferences = userPreferences,
        setlists = libraryState.knownSetlists,
        allSongs = libraryState.allSongs,
        indexedSongs = libraryState.indexedSongs,
        screenData = libraryState.screenData,
        isImporting = importController.isImporting,
        dialogHost = dialogHost,
        messageSink = messageSink,
        createSetlist = createSetlist,
        saveSetlist = saveSetlist,
        editSetlist = editSetlist,
        updateSetlist = updateSetlist,
        normalizeSearchText = normalizeSearchText,
        changeUserPreferences = { preferencesController.changeUserPreferences(it) },
    )
    internal val setlistDeletionController = setlistDeletionController(useCases = deletionUseCases.setlists)

    internal val exportController: ExportController = ExportController(
        scope = viewModelScope,
        dialogHost = dialogHost,
        messageSink = messageSink,
        screenData = libraryState.screenData,
        userPreferencesState = preferencesController.userPreferencesState,
        transpositions = overrides.transpositions,
        effectiveTempoOf = { songFileName, setlistFileName -> overrides.effectiveTempoOf(songFileName, setlistFileName) },
        effectiveCapoOf = { songFileName, setlistFileName -> overrides.effectiveCapoOf(songFileName, setlistFileName) },
        songRenderer = songRenderer,
        getSongContent = getSongContent,
        useCases = exportUseCases,
        updateUserPreferences = updateUserPreferences,
        pendingWrites = pendingWrites,
    )

    // Tuner

    internal val tunerController: TunerController = TunerController(
        scope = viewModelScope,
        tuner = tuner,
        userPreferences = userPreferences,
        pendingWrites = pendingWrites,
        backStack = navigator.backStack,
        visibleDialog = dialogHost.visibleDialog,
    )

    internal val appExitController: AppExitController = AppExitController(
        scope = viewModelScope,
        metronome = metronome,
        tuner = tuner,
        dialogHost = dialogHost,
        backStack = navigator.backStack,
        editorSession = editorSession,
        importWork = importWork,
        syncController = syncController,
        pendingWrites = pendingWrites,
        getSyncState = getSyncState,
        startScheduledSynchronization = startScheduledSynchronization,
        stopSilentClick = metronomeController::stopSilentClick,
    )

    private val isLeaving get() = appExitController.isLeaving

    // Dialogs

    /** See [isFirstLaunchAsync]. */
    private val isFirstLaunch = viewModelScope.isFirstLaunchAsync(isFirstRun)

    internal val firstRunController: FirstRunController = FirstRunController(
        scope = viewModelScope,
        isFirstLaunch = isFirstLaunch,
        dialogHost = dialogHost,
        messageSink = messageSink,
        importController = importController,
        importReport = importReportState.importReport,
        backStack = navigator.backStack,
        screenData = libraryState.screenData,
        userPreferencesState = preferencesController.userPreferencesState,
        songFilter = _songFilter,
        getScreenData = libraryUseCases.getScreenData,
        updateUserPreferences = updateUserPreferences,
        openOnboarding = { navigator.openOnboarding(isOpenedFromSettings = false) },
        isOnboardingOnLastStep = { navigator.isOnboardingOnLastStep },
        awaitAppOnScreen = { launchState.isAppOnScreen.first { it } },
    )

    private val spreadTheWordController = SpreadTheWordController(
        scope = viewModelScope,
        dialogHost = dialogHost,
        backStack = navigator.backStack,
        importController = importController,
        importReport = importReportState.importReport,
        syncState = syncController.syncState,
        screenData = libraryState.screenData,
        userPreferencesState = preferencesController.userPreferencesState,
        updateUserPreferences = updateUserPreferences,
    )

    internal val launchState: LaunchState = LaunchState(
        scope = viewModelScope,
        screenData = libraryState.screenData,
        songGroups = songListState.songGroups,
        listedSetlists = setlistsController.setlistsWithSongs,
        isDemoLibraryPending = firstRunController.isDemoLibraryPending,
        isEditorDraftRecoveryPending = editorSession.isEditorDraftRecoveryPending,
        editorDraftRecovery = editorSession.editorDraftRecovery,
        userPreferencesState = preferencesController.userPreferencesState,
        backStack = navigator.backStack,
        restoreNavigationState = { navigator.restoreNavigationState(it) },
    )

    init {
        navigator.addOnBackStackChanged { _, stack -> firstRunController.onBackStackChanged(stack) }
        navigator.addOnBackStackChanged(spreadTheWordController::onBackStackChanged)
        viewModelScope.launch { firstRunController.plantDemoLibraryOnFirstRun() }
        viewModelScope.launch { firstRunController.showWhatsNewOnVersionChange() }
        viewModelScope.launch { firstRunController.offerCrashReport() }
        viewModelScope.logBreadcrumbs(
            navigator = navigator,
            dialogHost = dialogHost,
            userPreferences = preferencesController.userPreferencesState.map { it.data },
            metronomePlayback = metronome.playback,
            tunerListening = tunerController.tunerState.map { it.listening },
            isImporting = importController.isImporting,
            songFilter = _songFilter,
        )
        // The origin is taken whatever happens next, so that it cannot be mistaken later for where another consent was asked from.
        syncController.startRestoring(isFirstLaunch = isFirstLaunch) {
            navigator.showSyncConsentAnswer(syncConsentOrigins.take(), savedDialogRestorer::reopenExport)
        }
        importController.startQueue(firstRunController.demoLibraryDecision)
        dialogHost.startClosingWithSong(
            songsByFileName = libraryState.songsByFileName,
            isLoading = libraryState.isLoading,
            songsBeingRenamed = songTextStore.songsBeingRenamed,
        )
        editorSession.startRecovery()
        savedDialogRestorer.start()
        modeEndings.start(viewModelScope, preferencesController.isPerformanceModeEnabled)
        randomPicksDraw.start(viewModelScope, preferencesController.userPreferences, preferencesController::changeUserPreferences)
        viewModelScope.launch {
            // From the first read on, so that a start with the songs switched off opens on the first screen left, not a missing songs screen.
            preferencesController.userPreferences.map { FeatureSwitches.of(it) }.distinctUntilChanged().collect { navigator.followFeatureSwitches(it) }
        }
        savedStateStore.startPersisting(
            songFilter = _songFilter,
            songPickerSelectedTags = songPickerState.songPickerSelectedTags,
            songPickerSelectedLanguages = songPickerState.songPickerSelectedLanguages,
            songsSearch = songListState.songsSearch,
            setlistsSearch = setlistsController.setlistsSearch,
        )
        fontScaleController.startEcho(userPreferences)
        fontScaleController.startSettle()
    }

    // Navigation

    fun selectTopLevelDestination(destination: CampfireDestination.TopLevel) = selectTopLevelDestination(destination, destinationWhenAtTop = null)

    /**
     * The chrome's Tools item (the navigation bar's, or a rail's too short for every item), opening [destination] (see
     * `toolsItemDestination`): pressed again on a tool at its top, it goes on to the first tool switched on, as the Settings
     * item goes on to its first tab.
     */
    fun selectToolsItem(destination: CampfireDestination.TopLevel) = selectTopLevelDestination(
        destination = destination,
        destinationWhenAtTop = CampfireDestination.TopLevel.tools.firstOrNull { it in preferencesController.topLevelDestinations.value },
    )

    private fun selectTopLevelDestination(destination: CampfireDestination.TopLevel, destinationWhenAtTop: CampfireDestination.TopLevel?) {
        val wasTunerShown = navigator.backStack.lastOrNull() == CampfireDestination.Tuner
        navigator.selectTopLevelDestination(destination, destinationWhenAtTop)
        // Only where the tab did open: a refused navigation would otherwise leave the mark for a tuner opened later without a tap.
        if (!wasTunerShown && navigator.backStack.lastOrNull() == CampfireDestination.Tuner) tunerController.markOpenedByTap()
    }

    /** The pages the onboarding shows with the features as they are now, see [onboardingSteps]. */
    internal fun onboardingSteps(preferences: UserPreferences?) = onboardingSteps(
        canConnectSync = syncController.syncProviders.isNotEmpty(),
        areChordsEnabled = preferences?.areChordsEnabled != false,
    )

    fun requestExit(onExit: () -> Unit, onCancelled: () -> Unit = {}) = appExitController.requestExit(onExit, onCancelled)

    /** See [AppExitController.settleSynchronizationBeforeExit]. Called off, it has let go of the batch a review on screen is about. */
    suspend fun settleSynchronizationBeforeExit(isCalledOff: () -> Boolean = { false }) = appExitController.settleSynchronizationBeforeExit(isCalledOff = isCalledOff).also { isEnding -> if (!isEnding) importReportState.close() }

    /** See [AppExitController.onCleared]. */
    override fun onCleared() = appExitController.onCleared()

    // Sync

    fun connectSyncProvider(providerId: SyncProviderId, completionPage: AuthorizationCompletionPage) {
        syncConsentOrigins.keep(
            syncConsentOriginOf(topDestination = navigator.backStack.lastOrNull(), visibleDialog = dialogHost.visibleDialog.value),
        )
        syncController.connectSyncProvider(providerId, completionPage)
    }
}
