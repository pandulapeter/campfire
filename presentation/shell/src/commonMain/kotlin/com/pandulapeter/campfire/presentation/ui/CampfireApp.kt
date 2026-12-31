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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import com.pandulapeter.campfire.presentation.ui.platform.keyboardLocals
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.platform.SharedTextPayload
import com.pandulapeter.campfire.presentation.ui.platform.areBeatHapticsFeltInBackground
import com.pandulapeter.campfire.presentation.ui.platform.rememberBeatHaptics
import com.pandulapeter.campfire.presentation.ui.components.LocalPopupRoom
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.LocalShowsShortcutHints
import com.pandulapeter.campfire.presentation.ui.platform.rememberHasHardwareKeyboard
import com.pandulapeter.campfire.presentation.ui.components.menu.LocalOverlayState
import com.pandulapeter.campfire.presentation.ui.components.menu.OverlayState
import com.pandulapeter.campfire.presentation.ui.components.rememberPopupRoom
import com.pandulapeter.campfire.presentation.ui.components.coverArt.ProvideCoverArtImageLoader
import com.pandulapeter.campfire.presentation.ui.pictures.LocalSongImageLoader
import com.pandulapeter.campfire.presentation.ui.platform.isDesktopPlatform
import com.pandulapeter.campfire.presentation.ui.platform.isLibraryEditableOutsideApp
import com.pandulapeter.campfire.presentation.localization.ApplyLanguagePreference
import com.pandulapeter.campfire.presentation.localization.currentLanguage
import com.pandulapeter.campfire.presentation.localization.layoutDirection
import com.pandulapeter.campfire.presentation.ui.state.following.FollowedLinksEffects
import com.pandulapeter.campfire.presentation.ui.theme.CampfireTheme
import com.pandulapeter.campfire.presentation.ui.theme.ProvideInterfaceScale
import com.pandulapeter.campfire.presentation.ui.update.AppUpdateGate
import com.pandulapeter.campfire.presentation.ui.messages.LocalMessagePlaces
import com.pandulapeter.campfire.presentation.ui.messages.MessagePlaces
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeHapticsEffect
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeNotificationEffect
import com.pandulapeter.campfire.presentation.ui.progress.WorkProgressBar
import com.pandulapeter.campfire.presentation.ui.state.importing.drawsItsOwnProgress
import com.pandulapeter.campfire.presentation.ui.progress.workProgress
import com.pandulapeter.campfire.presentation.ui.sync.SyncLifecycleEffects
import com.pandulapeter.campfire.presentation.ui.sync.rememberSyncNotifications
import com.pandulapeter.campfire.presentation.ui.launch.LaunchScreenGate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.onEach
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import com.pandulapeter.campfire.abc.api.AbcRenderer
import com.pandulapeter.campfire.presentation.ui.notation.LocalAbcRenderer
import com.pandulapeter.campfire.domain.api.importing.CropPastedLyricsUseCase
import com.pandulapeter.campfire.presentation.ui.workbench.LocalPastedLyricsCrop
import com.pandulapeter.campfire.presentation.ui.notation.LocalNotationCache
import com.pandulapeter.campfire.presentation.ui.notation.NotationCache
import com.pandulapeter.campfire.presentation.ui.notation.WarmNotationEngine
import com.pandulapeter.campfire.presentation.ui.navigation.LocalScreenPlayback

/**
 * The root of the shared Compose UI: theme, adaptive navigation chrome, the Navigation 3 display and the dialogs.
 *
 * @param urlOpener Opens the given URL in the platform's browser.
 * @param filesToImport Files the host handed over - opened with Campfire, shared to it, or dropped onto its window. An empty
 *   list says that some are being read, so that the app does not open on the song it was closed on meanwhile.
 * @param sharedTexts Texts shared to Campfire from another app, on Android; iOS's shell hands its shares over itself.
 * @param shareLinks Campfire links the system opened the app with (an App Link, a Universal Link, the `campfire://s/`
 *   scheme, a browser tab's address), each already read by `ShareLinks.parse`; texts that are links arrive through
 *   [sharedTexts] and the paste instead.
 * @param onAppReady Called once the app itself is on screen - the same moment `LaunchScreen` is taken away - for the
 *   shells that open on a startup screen of their own and are able to hold it there: Android's system splash and the
 *   loading screen of the web build. Every one of those is otherwise taken away by the first frame the app draws,
 *   and that frame is `LaunchScreen` rather than the app - so without this they would hand over to it and the user
 *   would watch two startup screens in a row.
 * @param onBackgroundColorChanged Called with the theme's background color whenever it changes, every frame of a
 *   cross fade included, for the shells whose window shows a color of its own where the app has not drawn yet: the
 *   desktop's, when it is resized faster than the app is laid out again.
 */
@Composable
fun CampfireApp(
    viewModel: CampfireViewModel = koinViewModel(),
    urlOpener: (String) -> Unit,
    filesToImport: Flow<List<ImportedFile>> = emptyFlow(),
    sharedTexts: Flow<SharedTextPayload> = emptyFlow(),
    shareLinks: Flow<SharedLink> = emptyFlow(),
    onAppReady: () -> Unit = {},
    onBackgroundColorChanged: (Color) -> Unit = {},
) {
    prefetchLazyGridsWithoutCacheWindow()
    ImportHandOverEffects(viewModel = viewModel, filesToImport = filesToImport, sharedTexts = sharedTexts, shareLinks = shareLinks)
    val showSyncNotification = rememberSyncNotifications(viewModel.syncController.syncState)
    ImportNotificationEffect()
    MediaControlsEffect(viewModel)
    MetronomeHapticsEffect(viewModel.metronomeController)
    ProvideCoverArtImageLoader()
    LibraryRefreshEffects(viewModel)
    SyncLifecycleEffects(viewModel.syncController)
    FollowedLinksEffects(viewModel.followedLinksController)
    // The editor's unsaved text goes to disk whenever the app stops being the one in front, and a waiting sync run
    // starts, see AppExitController.onAppPaused. ON_PAUSE rather than ON_STOP: it always comes first, and an app swiped
    // away from iOS's app switcher may never have got any further. The run is handed to the platform right here, while
    // the app is still in front: waiting for it to reach the composition would mean waiting for a frame, and a phone
    // whose screen was just turned off pauses and stops the app with none in between.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { viewModel.appExitController.onAppPaused()?.let(showSyncNotification) }
    // A click that cannot sound is stopped once the app has been out of sight for a moment, see
    // MetronomeController.onAppStopped. ON_STOP rather than ON_PAUSE: Control Center or a notification shade pulled over
    // the app pauses it with the click still in view.
    val areBeatsFeltInBackground = areBeatHapticsFeltInBackground && rememberBeatHaptics() != null
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.metronomeController.onAppStopped(areBeatsFeltInBackground = areBeatsFeltInBackground)
        viewModel.randomPicksDraw.onAppStopped()
    }
    // Coming back to the app on the song list after a stay away opens it again, for the random picks too (RandomPicksDraw).
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        viewModel.metronomeController.onAppStarted()
        viewModel.pendingWrites.onAppStarted()
        viewModel.randomPicksDraw.onAppStarted(isSongsOnTop = viewModel.navigator.backStack.lastOrNull() == CampfireDestination.Songs)
    }
    val rootPreferences by rememberRootPreferences(viewModel.userPreferences)
    val arePreferencesLoaded by viewModel.preferencesController.arePreferencesLoaded.collectAsStateWithLifecycle()
    ApplyLanguagePreference(rootPreferences.language)
    // Menus are counted into the view model's own overlay state rather than a global, so the key handlers and the web
    // build's history that read it read the one this app is composed with.
    CompositionLocalProvider(
        LocalLayoutDirection provides currentLanguage.value.layoutDirection,
        LocalOverlayState provides viewModel.dialogHost.overlayState,
        LocalScreenPlayback provides viewModel.navigator.playback,
        *keyboardLocals(),
        *rootPreferences.locals(),
        LocalPopupRoom provides rememberPopupRoom(),
        LocalShowsShortcutHints provides rememberHasHardwareKeyboard(),
        LocalAbcRenderer provides koinInject<AbcRenderer>(),
        LocalPastedLyricsCrop provides koinInject<CropPastedLyricsUseCase>(),
        LocalNotationCache provides remember { NotationCache() },
        LocalSongImageLoader provides viewModel.songImages,
        LocalMessagePlaces provides remember { MessagePlaces() },
    ) {
        // The flow is handed over rather than collected here, so a change of the library recomposes nothing.
        WarmNotationEngine(songs = viewModel.libraryState.allSongs)
        CampfireTheme(
            uiMode = rootPreferences.uiMode,
            themeColor = rootPreferences.themeColor,
            accentColor = rootPreferences.accentColor,
            backgroundWarmth = rootPreferences.backgroundWarmth,
        ) { areFontsIn, isThemeSettled, launchScreenColors ->
            val backgroundColor = MaterialTheme.colorScheme.background
            SideEffect { onBackgroundColorChanged(backgroundColor) }
            val overlayState = viewModel.dialogHost.overlayState
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .appKeyboardShortcuts(viewModel)
                    .notingPointerPresses(overlayState),
            ) {
                CountTextInputSessions(overlayState) {
                    // Nothing is composed until the preferences have been read: they decide the palette and the language,
                    // and the app would otherwise open on the system's guess at both and correct itself a frame later - in
                    // an accent color the user did not choose, with labels in a language they did not choose either.
                    // Waiting costs the one frame it takes to read a small file, and even that frame is not empty: the
                    // window is already painted in the theme's background, which is the one color the palettes agree on
                    // within a light or a dark scheme. The fonts are waited for too, see CampfireTheme's content.
                    if (arePreferencesLoaded && areFontsIn) {
                        // The launch screen is left out of the interface scale: it hands over from the startup screens of the
                        // platforms, which draw the mark at its unscaled size.
                        ProvideInterfaceScale {
                            // Inside the theme, so that the one screen it can put in the way of the app is drawn in the colors
                            // the user chose, and above the language preference, so that it is in the language they chose too.
                            AppUpdateGate(
                                isAppOnScreenFlow = viewModel.launchState.isAppOnScreen,
                                hasUnsavedEditorChangesFlow = viewModel.editorSession.hasUnsavedEditorChanges,
                                visibleDialogFlow = viewModel.dialogHost.visibleDialog,
                                isOnboardingOpen = { viewModel.navigator.backStack.any { it is CampfireDestination.Onboarding } },
                                isSyncingFlow = viewModel.syncController.isSyncing,
                                queuedImportCountFlow = viewModel.importController.queuedImportCount,
                                metronomePlaybackFlow = viewModel.metronomeController.metronomePlayback,
                                updateChecker = koinInject(),
                                openUrl = urlOpener,
                            ) {
                                CampfireContent(viewModel = viewModel, urlOpener = urlOpener)
                            }
                        }
                    }
                    LaunchScreenGate(
                        launchState = viewModel.launchState,
                        arePreferencesLoaded = arePreferencesLoaded,
                        isThemeSettled = isThemeSettled,
                        launchScreenColors = launchScreenColors,
                        onAppReady = onAppReady,
                    )
                    AppWorkProgressBar(
                        modifier = Modifier.align(Alignment.TopCenter),
                        viewModel = viewModel,
                    )
                }
            }
        }
    }
}

/**
 * Tells [overlayState] of every press, in the initial pass and never consumed, so that the press still does whatever it
 * does underneath: a tap or the start of a scroll elsewhere is what tells a stepper's field that typing is over. Told
 * again in the final pass, once what is under the press could take the typing over.
 */
private fun Modifier.notingPointerPresses(overlayState: OverlayState) = pointerInput(overlayState) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type == PointerEventType.Press) {
                event.changes.forEach { overlayState.onPointerPressed(it.position) }
                awaitPointerEvent(PointerEventPass.Final)
                overlayState.onPointerPressHandled()
            }
        }
    }
}

/** The [WorkProgressBar], reading its work in a scope of its own, so that every file it counts recomposes only the bar. */
@Composable
private fun AppWorkProgressBar(
    modifier: Modifier,
    viewModel: CampfireViewModel,
) {
    val isImporting by viewModel.importController.isImporting.collectAsStateWithLifecycle()
    val isDemoLibraryPending by viewModel.firstRunController.isDemoLibraryPending.collectAsStateWithLifecycle()
    val importProgress by viewModel.importController.importProgress.collectAsStateWithLifecycle()
    val isAddingToReview by viewModel.importController.isAddingToReview.collectAsStateWithLifecycle()
    val isEditingSongs by viewModel.selectionEditing.isEditingSongs.collectAsStateWithLifecycle()
    val syncState by viewModel.syncController.syncState.collectAsStateWithLifecycle()
    val isFittingPictures by viewModel.pictureWork.isShown.collectAsStateWithLifecycle(initialValue = false)
    val importReport by viewModel.importReportState.importReport.collectAsStateWithLifecycle()
    WorkProgressBar(
        modifier = modifier,
        progress = workProgress(
            isProgressOnScreen = viewModel.navigator.backStack.lastOrNull() == CampfireDestination.ImportReport && importReport.drawsItsOwnProgress,
            isImporting = isImporting,
            isDemoLibraryPending = isDemoLibraryPending,
            importProgress = importProgress,
            isAddingToReview = isAddingToReview,
            isEditingSongs = isEditingSongs,
            isFittingPictures = isFittingPictures,
            syncProgress = (syncState as? SyncState.Connected)?.progress,
        ),
    )
}

/**
 * A library the user can reach from outside the app (the desktop folder, the iOS Files app) can also change
 * while the app is away, so it is read again whenever Campfire comes back to the front: ON_START, which is iOS
 * entering the foreground and the desktop window being restored, and not ON_RESUME, which iOS also sends after
 * Control Center, a notification or a system alert. One only the app can see - Android's private storage, the
 * browser's origin private file system - cannot change behind its back, and re-reading every song on each window
 * focus would be cost with nothing to show for it.
 *
 * The desktop window also answers to its focus, since a song edited in another window next to it is brought back
 * with a click rather than a restore - but only once the last rescan is old enough, so that switching between
 * two windows does not re-read the library every time.
 *
 * The first start and the first resume are the ones that follow the initial load, and are skipped.
 */
@Composable
private fun LibraryRefreshEffects(viewModel: CampfireViewModel) {
    if (isLibraryEditableOutsideApp) {
        var hasStartedBefore by remember { mutableStateOf(false) }
        LifecycleEventEffect(Lifecycle.Event.ON_START) {
            if (hasStartedBefore) viewModel.libraryState.refresh() else hasStartedBefore = true
        }
        if (isDesktopPlatform) {
            var hasResumedBefore by remember { mutableStateOf(false) }
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                if (hasResumedBefore) viewModel.libraryState.refreshIfStale() else hasResumedBefore = true
            }
        }
    }
}

/** Hands what the platform shell passes in (see [CampfireApp]'s parameters of the same names) to the import. */
@Composable
private fun ImportHandOverEffects(
    viewModel: CampfireViewModel,
    filesToImport: Flow<List<ImportedFile>>,
    sharedTexts: Flow<SharedTextPayload>,
    shareLinks: Flow<SharedLink>,
) {
    val launchState = viewModel.launchState
    LaunchedEffect(filesToImport) { filesToImport.onEach { launchState.onOpenedForSomething() }.filter { it.isNotEmpty() }.collect(viewModel.importController::importFiles) }
    LaunchedEffect(sharedTexts) { sharedTexts.onEach { launchState.onOpenedForSomething() }.collect(viewModel.pastedSongController::importSharedText) }
    LaunchedEffect(shareLinks) { shareLinks.onEach { launchState.onOpenedForSomething() }.collect { viewModel.sharedLinkFollowing.open(it) } }
}

/**
 * Counts every platform text input session opened under [content] into [overlayState], which every editable field opens
 * while it is focused, so the root's `?` can tell a field is being typed in. The interceptor is remembered: a new one
 * tears an open session down and starts it again. A session ends by being cancelled, which runs the `finally`.
 */
@Composable
private fun CountTextInputSessions(overlayState: OverlayState, content: @Composable () -> Unit) {
    val interceptor = remember(overlayState) {
        PlatformTextInputInterceptor { request, nextHandler ->
            overlayState.onTextInputStarted()
            try {
                nextHandler.startInputMethod(request)
            } finally {
                overlayState.onTextInputEnded()
            }
        }
    }
    InterceptPlatformTextInput(interceptor = interceptor, content = content)
}

/** What plays, handed to the platform's media controls. */
@Composable
private fun MediaControlsEffect(viewModel: CampfireViewModel) = MetronomeNotificationEffect(
    metronomeController = viewModel.metronomeController,
    songsByFileNameFlow = viewModel.libraryState.songsByFileName,
    userPreferencesFlow = viewModel.userPreferences,
    getStoredCoverArt = koinInject(),
)
