/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience.AudiencePublisher
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll.SongBackStop
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll.autoScrollCoverOf
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.readAfterDock
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.DOCK_TRAVERSAL_INDEX
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.DockMetronome
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.DockPagerBarCard
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.DockPagerBarTempo
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.DockSidePanel
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.dockCornerBeside
import com.pandulapeter.campfire.presentation.ui.components.PaddingBesidePanel
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.SongDock
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.SongDockState
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.rememberDockMetronome
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.DockTuner
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.rememberSongDock
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.drawing.AppBarOrDrawingBar
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.drawing.LocalSongDrawingMode
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.drawing.rememberSongDrawingMode
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.drawing.StopPlayingToDraw
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.drawing.restsWhileDrawing
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.drawing.drawingShortcuts
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen.LocalSongFullscreenStage
import com.pandulapeter.campfire.presentation.ui.songView.firstSection.SongPlayingControls
import com.pandulapeter.campfire.presentation.ui.songView.grid.pageCount
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen.AppBarOrFullscreenStrip
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen.PagerBarOutsideFullscreen
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen.SongDetailsFullscreenStrip
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen.ignoringSecondClickOfFullscreen
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen.rememberPaddingOutsideFullscreen
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen.rememberSongFullscreenStage
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen.sharedBy
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.SongEditTarget
import com.pandulapeter.campfire.presentation.ui.songInfo.hasMissingAttachments
import com.pandulapeter.campfire.presentation.ui.metronome.SongTiming
import com.pandulapeter.campfire.presentation.ui.metronome.isSoundPlaying
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.pictures.LocalSongImageLoader
import com.pandulapeter.campfire.presentation.ui.songBacking.LocalSongBackingControls

/**
 * The lyrics (and chords) of a song, or of a setlist's songs in a pager. **How the song is played is set from its key
 * chip** in the app bar (the key, the transposition, and the capo, see [SongPlayingControls]) and the dock under the song
 * ([SongDock]: the song's chords, its scale suggestions, and the tempo chip), so the song starts at its first line.
 *
 * The text size is a row at the end of the bar's overflow menu ([MenuStepperRow]). It can also be changed with a pinch
 * or Ctrl / Cmd + scroll on the content itself, see [fontScaleGestures], and on the desktop and the web with Ctrl / Cmd
 * + plus, minus and zero, which the window answers (`FontScaleController.zoomSongText`).
 *
 * When there is more than one song to page through, or the song is read from a setlist of any length, a
 * [SongPagerControls] row under the dock and the side panel alike offers the same paging as the swipe gesture, along
 * with the name of the setlist and the position of the current song in it.
 *
 * The arrow keys do both without either gesture, see [songKeyboardShortcuts].
 *
 * @param settledWidth The width this screen has once the navigation chrome has finished animating. While a
 * navigation transition is running the screen is still as narrow as the rail next to it leaves it, and laying the
 * lyrics out for that would flow them into fewer columns for the duration of the transition, only to reflow them
 * once the rail is gone. Only the width needs this: the bar that could change the height instead of the width is
 * only used on windows narrow enough for a single column.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongDetailsScreen(
    modifier: Modifier = Modifier,
    holders: SongDetailsHolders,
    destination: CampfireDestination.SongDetails,
    settledWidth: Dp,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
) {
    val setlists by holders.libraryState.knownSetlists.collectAsStateWithLifecycle()
    val songTexts by holders.songTextStore.songTexts.collectAsStateWithLifecycle()
    val userPreferences by holders.userPreferences.collectAsStateWithLifecycle()
    // Only what is drawn over the screen, which the keys are then meant for instead.
    val visibleDialog by holders.dialogHost.visibleDialog.collectAsStateWithLifecycle()
    val isPerformanceModeEnabled by holders.preferencesController.isPerformanceModeEnabled.collectAsStateWithLifecycle()
    // A preview of songs an import has not written yet is read only like performance mode, since nothing of it is the
    // library's to change: its pages are the plan's, see ImportPreviewState.
    val importPreview = rememberImportPreviewState(holders = holders, destination = destination)
    val isImportPreview = destination.importPreview != null
    val isReadOnly = isImportPreview || isPerformanceModeEnabled || setlists.any { it.fileName == destination.setlistFileName && it.isArchived }
    val songsBeingRenamed by holders.songTextStore.songsBeingRenamed.collectAsStateWithLifecycle()
    val songLookup by holders.libraryState.songLookup.collectAsStateWithLifecycle()
    val librarySongs = rememberLibrarySongs(destination, songLookup, songsBeingRenamed)
    val resolvedSongs = if (isImportPreview) importPreview?.songs else librarySongs
    val songs = resolvedSongs.orEmpty()
    val pagerState = rememberPagerState(initialPage = destination.initialIndex.coerceIn(0, maxOf(0, songs.lastIndex))) { songs.size }
    val pageKey = rememberPageKeys(songs = songs, isImportPreview = isImportPreview)
    // The stretch every composed page is headed for, by its song's file name, where the song changes its tempo or time
    // signature further down: what the click and the app bar's tempo follow, see SongDetailsPage's onTimingChanged.
    val songTimings = remember { mutableStateMapOf<String, SongTiming>() }
    val currentSong = songs.getOrNull(pagerState.currentPage)
    SongDetailsEffects(
        holders = holders,
        destination = destination,
        importPreview = importPreview,
        resolvedSongs = resolvedSongs,
        pagerState = pagerState,
        currentPage = pagerState.currentPage,
        songTimings = songTimings,
        songTexts = songTexts,
        userPreferences = userPreferences,
        onBack = onBack,
    )
    val canPage = songs.size > 1
    // A setlist of one song is still a setlist being played, so it keeps the bar that names it; only a song opened
    // from the library, with nothing before or after it, goes without one.
    val hasPagerControls = canPage || (destination.setlistFileName != null && songs.isNotEmpty())
    val setlist = destination.setlistFileName?.let { fileName -> setlists.firstOrNull { it.fileName == fileName } }
    val setlistSlots = rememberSetlistSlots(setlist, songs)
    val shouldShowChords = userPreferences?.areChordsEnabled != false
    val tools = songDetailsToolsOf(userPreferences, isImportPreview)
    val backingControls = rememberSongBackingControls(holders, tools.isBackingEnabled, destination, readFileName = currentSong?.fileName)
    val chordDiagrams = rememberChordDiagrams(userPreferences = userPreferences, isImportPreview = isImportPreview)
    val openCurrentSongInfo = rememberOpenSongInfo(
        holders = holders,
        song = currentSong?.takeIf { !isImportPreview },
        songText = currentSong?.let { songTexts[it.fileName] },
        isReadOnly = isReadOnly, areAttachmentsEnabled = userPreferences?.isAttachmentsEnabled != false,
    )
    val chordSpelling = userPreferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default
    val outsidePadding = rememberPaddingOutsideFullscreen(contentPadding, holders.navigator.songFullscreen.isOn(destination))
    val dock = rememberSongDock(userPreferences, chordDiagrams, hasPagerBar = hasPagerControls, isImportPreview = isImportPreview, isHidden = holders.navigator.songFullscreen.isOn(destination), backing = backingControls, contentPadding = outsidePadding, targetPage = pagerState.targetPage, songKeyOf = { page -> songs.getOrNull(page)?.fileName }, songText = songs.getOrNull(pagerState.targetPage)?.let { songTexts[it.fileName] }, dockFacts = holders.songTextStore.dockFacts, tuner = remember(holders.openTunerSheet) { DockTuner(onClick = holders.openTunerSheet, isOpen = { visibleDialog is DialogType.Tuner }) }.takeIf { tools.isTunerInCard })
    // The side panel covers the end inset for what stands beside it, which keeps only what of it is still its own.
    val songPadding = remember(contentPadding, dock) { PaddingBesidePanel(contentPadding) { dock.panelWidth } }
    val isUncovered = isSongDetailsUncovered(visibleDialog, holders.navigator.backStack.lastOrNull(), destination)
    val drawingMode = rememberSongDrawingMode(holders, userPreferences, currentSong?.fileName, currentSong?.let { songTexts[it.fileName] }, isOffered = !isContentLocked(currentSong, isReadOnly))
    val isDrawing = drawingMode.active != null
    val fullscreen = rememberSongFullscreenStage(holders.navigator.songFullscreen, destination, dock, hasPagerControls)
    val steps = rememberSongDetailsSteps(
        pagerState = pagerState, steppers = dock.steppers,
        songs = songs,
        currentSong = currentSong,
        userPreferences = userPreferences,
        cover = autoScrollCoverOf(visibleDialog, holders.navigator.backStack.lastOrNull()),
        writeSpeed = holders.preferencesController::setAutoScrollSpeed,
        isSetlist = destination.setlistFileName != null && !isImportPreview,
        backing = backingControls,
        isHeldToSong = isDrawing,
        backStop = SongBackStop(playback = holders.navigator.playback, isSoundPlaying = isSoundPlaying(holders.metronomeController), stopSound = holders.metronomeController::stopSound),
    )
    if (isDrawing) StopPlayingToDraw(steps.autoScrolling, backingControls?.playback, currentSong?.fileName, holders.metronomeController)
    val songActions = rememberEditorRoundTrip(holders, steps.current, currentSong?.fileName, songTexts, userPreferences, shouldShowChords, steps.isContinuous)
    AudiencePublisher(holders.audienceController, songs, pagerState, dock, steps, holders.songRenderer, userPreferences, isImportPreview)
    Column(
        modifier = modifier
            .fillMaxSize().keepScreenOn().sharedBy(fullscreen.pagesRoom).ignoringSecondClickOfFullscreen { holders.navigator.songFullscreen.isOn(destination) }
            .drawingShortcuts(drawingMode, isUncovered)
            .songDetailsKeyboardShortcuts(
                currentPageScrollState = { steps.current.scrollState },
                coroutineScope = steps.coroutineScope,
                pageStepper = steps.pageStepper,
                canStepBack = steps.canStepBackInSong || steps.hasPreviousSongToStepTo,
                canStepForward = steps.canStepForwardInSong || steps.hasNextSongToStepTo,
                hasPreviousSong = canPage && !isDrawing && pagerState.targetPage > 0,
                hasNextSong = canPage && !isDrawing && pagerState.targetPage < songs.lastIndex,
                isUncovered = isUncovered,
                stepActions = steps.stepActions,
                space = SongSpaceKey(steps = steps, backingControls = backingControls, currentSongFileName = currentSong?.fileName).takeUnless { isDrawing },
                songActions = songActions,
                librarySong = currentSong?.takeIf { !isPerformanceModeEnabled && !isImportPreview && !isDrawing },
                setlistFileName = destination.setlistFileName,
                importPreview = importPreview,
                importController = holders.importController,
                playingKeys = SongPlayingKeys(overrides = holders.overrides, isKeyShown = isKeyShown(shouldShowChords, destination.setlistFileName), isTempoShown = tools.isMetronomeEnabled).takeUnless { isReadOnly },
            ),
    ) {
        AppBarOrFullscreenStrip(
            stage = fullscreen,
            strip = { SongDetailsFullscreenStrip(holders, songs, pagerState, steps, dock, destination.setlistFileName, setlistSlots, isPositionShown = hasPagerControls, userPreferences) },
        ) { AppBarOrDrawingBar(drawingMode, settledWidth) { SongDetailsAppBar(
            holders = holders,
            songActions = songActions,
            destination = destination,
            currentSong = currentSong,
            currentSongText = currentSong?.let { songTexts[it.fileName] },
            isReadOnly = isReadOnly,
            isPerformanceModeEnabled = isPerformanceModeEnabled,
            shouldShowChords = shouldShowChords,
            isTunerInMenu = tools.isTunerInMenu(hasInstrumentCard = dock.rows.hasInstrumentCard),
            targetPage = { pagerState.targetPage },
            // Nothing is fetched for a song that is not in the library.
            isCoverArtEnabled = userPreferences?.isCoverArtEnabled == true && !isImportPreview,
            chordSpelling = chordSpelling,
            userPreferences = userPreferences,
            openCurrentSongInfo = openCurrentSongInfo,
            songs = songs,
            settledWidth = settledWidth,
            contentPadding = contentPadding,
            onBack = onBack,
            onDrawClicked = drawingMode.start,
        ) } }
        // The paging bar, or the dock without one, sits below the pager and covers the bottom inset for it, so the pages
        // only keep the padding that is still theirs to apply.
        val baseBottom = (contentPadding.calculateBottomPadding() - dock.height - if (hasPagerControls) contentPadding.calculateBottomPadding() * fullscreen.pagerBarShare else 0.dp).coerceAtLeast(0.dp)
        val metronome = rememberDockMetronome(holders.metronomeController, holders.libraryState, holders.songTextStore)
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f).remeasuredWithDock(dock.height)) {
                PagesAbovePreviewBar(
                    modifier = Modifier.weight(1f).fillMaxWidth().readAfterDock(),
                    baseBottom = baseBottom,
                    bar = { SongPreviewBar(holders, importPreview, pagerState.currentPage, songPadding, baseBottom) },
                ) { bottomPadding ->
                    // A preview's pictures are the ones its review brings, which no shelf keeps before Import.
                    CompositionLocalProvider(LocalSongImageLoader provides (importPreview?.images ?: LocalSongImageLoader.current), LocalSongBackingControls provides backingControls, LocalSongDrawingMode provides drawingMode, LocalSongFullscreenStage provides fullscreen) {
                        SongDetailsPager(
                            modifier = Modifier.fillMaxSize().turningToPickedSong(holders.navigator.setlistJump, destination, songs, pagerState, dock.steppers),
                            contentPadding = songPadding,
                            songTextStore = holders.songTextStore,
                            songTexts = songTexts,
                            lyricsModels = holders.songLyricsModels,
                            overrides = holders.overrides,
                            preferencesController = holders.preferencesController,
                            fontScaleController = holders.fontScaleController,
                            songRenderer = holders.songRenderer,
                            dialogHost = holders.dialogHost,
                            destination = destination,
                            importPreview = importPreview,
                            pageKey = pageKey,
                            songs = songs,
                            pagerState = pagerState,
                            dock = dock,
                            songTimings = songTimings,
                            isReadOnly = isReadOnly,
                            chordSpelling = chordSpelling,
                            shouldShowChords = shouldShowChords,
                            isMetronomeEnabled = tools.isMetronomeEnabled,
                            onBackingOffered = { song -> holders.editorSession.openEditor(song.fileName, addsBacking = true) },
                            canPage = canPage,
                            settledWidth = settledWidth - dock.panelTarget,
                            pageContentPadding = pagesPadding(contentPadding, songPadding, bottomPadding), restContentPadding = fullscreen.restPaddingOf(contentPadding),
                            chordDiagrams = chordDiagrams,
                            // The room the pages have changes on every frame the dock grows, shrinks, or slides its panel in, so
                            // the pages decide their grid only once it is at rest, see SongDetailsPage's isViewportSettled.
                            isViewportSettled = { fullscreen.isSettledBeside(dock) },
                            steps = steps,
                        )
                    }
                }
                SongDock(modifier = Modifier.restsWhileDrawing(isDrawing), dock = dock, metronome = metronome, contentPadding = remember(outsidePadding, dock) { PaddingBesidePanel(outsidePadding) { dock.panelWidth } }, targetPage = pagerState.targetPage, isAtRest = { fullscreen.isSettledBeside(dock) })
            }
            DockSidePanel(modifier = Modifier.restsWhileDrawing(isDrawing), dock = dock, metronome = metronome, contentPadding = outsidePadding, targetPage = pagerState.targetPage, hasPagerBar = hasPagerControls)
        }
        if (hasPagerControls) PagerBarOutsideFullscreen(fullscreen) {
            SetlistPagerBar(modifier = Modifier.restsWhileDrawing(isDrawing), setlistTitle = setlist?.title, setlistSlots = setlistSlots, pagerState = pagerState, songs = songs, steps = steps, contentPadding = outsidePadding, dock = dock, metronome = metronome, onPositionClicked = setlist?.fileName?.takeIf { canPage && !isImportPreview }?.let { { holders.dialogHost.showDialog(DialogType.SetlistSongs(it)) } })
        }
    }
}

/**
 * Each page's place in [setlist], the missing files included, which is what the setlist's rows are numbered by: a setlist
 * is read by its own order, and "2 / 3" over the song its screen calls number 3 would read as a mistake. The pages only
 * count themselves where one of them cannot be placed - the setlist is gone, or the library has not caught up with a
 * change to it yet - so that two numberings are never mixed in one bar.
 */
@Composable
private fun rememberSetlistSlots(setlist: Setlist?, songs: List<Song>) =
    remember(setlist, songs) { setlist?.let { buildSetlistSlots(it.entries, it.closingBreaks, songs.map { song -> song.fileName }) } }

/** What the pages keep clear: the start of [contentPadding], the end of [songPadding], which is beside the side panel, and [bottom]. */
@Composable
private fun pagesPadding(contentPadding: PaddingValues, songPadding: PaddingValues, bottom: Dp): PaddingValues {
    val layoutDirection = LocalLayoutDirection.current
    return PaddingValues(start = contentPadding.calculateStartPadding(layoutDirection), end = songPadding.calculateEndPadding(layoutDirection), bottom = bottom)
}

/** [SongDetailsPreviewBar] for [importPreview] on the page the pager is on ([currentPage]), padded by [contentPadding]. */
@Composable
private fun SongPreviewBar(
    holders: SongDetailsHolders,
    importPreview: ImportPreviewState?,
    currentPage: Int,
    contentPadding: PaddingValues,
    baseBottom: Dp,
) = SongDetailsPreviewBar(
    holders = holders,
    importPreview = importPreview,
    currentPage = currentPage,
    isAddingToReview = holders.importController.isAddingToReview.collectAsStateWithLifecycle().value,
    contentPadding = contentPadding,
    layoutDirection = LocalLayoutDirection.current,
    baseBottom = baseBottom,
)

/**
 * [SongPagerControls] for a setlist read through [songs], stepping with [steps], as wide as the screen under the dock and
 * the side panel alike, on their surface, and read by screen readers with them, holding the [dock]'s controls where it
 * hands them over (`DockControlsPlace.PAGER_BAR`). Where nothing stands on the surface above it (no rows under the song in
 * [dock]; an import preview's card floats over it) its top corners are rounded as the dock's would be, but the end one
 * under the side panel, which it meets square.
 */
@Composable
private fun SetlistPagerBar(
    modifier: Modifier = Modifier,
    setlistTitle: String?,
    setlistSlots: SetlistSlots?,
    pagerState: PagerState,
    songs: List<Song>,
    steps: SongDetailsSteps,
    contentPadding: PaddingValues,
    dock: SongDockState,
    metronome: DockMetronome,
    onPositionClicked: (() -> Unit)?,
) = SongPagerControls(
    modifier = modifier
        .clip(
            RoundedCornerShape(
                // Following the dock's height and the panel's width as they glide, so that no notch opens at the seam.
                topStart = dockCornerBeside(dock.height),
                topEnd = dockCornerBeside(maxOf(dock.height, dock.panelWidth)),
            ),
        )
        // Read with the dock, after it and before the song, as its last row was.
        .semantics {
            isTraversalGroup = true
            traversalIndex = DOCK_TRAVERSAL_INDEX
        },
    setlistTitle = setlistTitle,
    setlistSlots = setlistSlots,
    currentPage = pagerState.currentPage,
    targetPage = pagerState.targetPage,
    pageCount = songs.size,
    contentPadding = contentPadding,
    nextSong = nextSongOf(songs, pagerState, steps, setlistSlots),
    onPositionClicked = onPositionClicked,
    onStep = steps.pageStepper::step,
    onConfirmNextSong = { steps.stepForward(null) },
    start = { DockPagerBarCard(dock = dock, targetPage = pagerState.targetPage) },
    end = { DockPagerBarTempo(dock = dock, metronome = metronome, targetPage = pagerState.targetPage) },
)

/**
 * What the song details screen does rather than draws: it closes once there is nothing left to show, asks the questions
 * a song is the moment for, follows the pager, and reads the texts of the pages around the one being read.
 */
@Composable
private fun SongDetailsEffects(
    holders: SongDetailsHolders,
    destination: CampfireDestination.SongDetails,
    importPreview: ImportPreviewState?,
    resolvedSongs: List<Song>?,
    pagerState: PagerState,
    currentPage: Int,
    songTimings: SnapshotStateMap<String, SongTiming>,
    songTexts: Map<String, String>,
    userPreferences: UserPreferences?,
    onBack: () -> Unit,
) {
    val isImportPreview = destination.importPreview != null
    val songs = resolvedSongs.orEmpty()
    LaunchedEffect(resolvedSongs?.isEmpty()) {
        if (shouldCloseSongDetails(isImportPreview, resolvedSongs, holders.navigator.backStack.lastOrNull(), destination)) holders.navigator.settledSongs.closeByItself(onBack)
    }
    CloseImportPreviewWithoutReview(
        importReport = holders.importReportState.importReport,
        backStack = holders.navigator.backStack,
        destination = destination,
        importPreview = importPreview,
        onBack = onBack,
    )
    val questions = rememberSongQuestions(holders.dialogHost, holders.navigator.backStack, destination, pagerState)
    FollowPager(
        onPageSettled = holders.navigator::onSongDetailsPageSettled,
        onPageChanged = holders.metronomeController::onSongDetailsPageChanged,
        destination = destination,
        songs = songs,
        pagerState = pagerState,
        songTimings = songTimings,
    )
    if (!isImportPreview) {
        AskForChordNamesOnce(
            preferencesController = holders.preferencesController,
            playingOverrides = holders.overrides.playingOverrides,
            songTextStore = holders.songTextStore,
            dialogHost = holders.dialogHost,
            backStack = holders.navigator.backStack,
            songRenderer = holders.songRenderer,
            song = songs.getOrNull(currentPage),
            destination = destination,
            questions = questions,
        )
    }
    if (importPreview != null) {
        InferImportPreviewKeys(
            inferredKeys = holders.songTextStore.inferredKeys,
            importReport = holders.importReportState.importReport,
            importPreview = importPreview,
            currentPage = currentPage,
        )
    } else if (!isImportPreview) {
        LoadSongTexts(songTextStore = holders.songTextStore, songs = songs, currentPage = currentPage, songTexts = songTexts)
    }
}

/**
 * Opens the sheet of what [song] is, from the app bar's title and its menu, or null where it is not offered. Performance
 * mode edits nothing, so there it is only offered where it has something in it, and it is read from the song's text, so
 * nowhere before that is at hand. Outside performance mode it is offered wherever the text is, so nothing of the text
 * needs to be read for it. A preview ([song] null) offers none: the sheet reads and writes the library's file, which the
 * preview's song is not yet.
 */
@Composable
private fun rememberOpenSongInfo(
    holders: SongDetailsHolders,
    song: Song?,
    songText: String?,
    isReadOnly: Boolean,
    areAttachmentsEnabled: Boolean,
): SongInfoOpener? {
    val isContentLocked = isContentLocked(song, isReadOnly)
    val fileSizes by holders.songAttachmentEditing.fileSizes.collectAsStateWithLifecycle()
    val isAttachmentMissing = remember(songText, fileSizes, isContentLocked, areAttachmentsEnabled) {
        !isContentLocked && areAttachmentsEnabled && songText != null && hasMissingAttachments(songText, fileSizes)
    }
    val hasSongInfo = remember(songText, isContentLocked, areAttachmentsEnabled) {
        isContentLocked && songText?.let { holders.songMetadataEditing.hasSongInfo(it, areAttachmentsEnabled) } == true
    }
    if (song == null || songText == null || (isContentLocked && !hasSongInfo && !FollowedName.isFollowed(song.fileName))) return null
    return SongInfoOpener(isAttachmentMissing = isAttachmentMissing) {
        holders.dialogHost.showDialog(DialogType.SongInfo(song = song, target = SongEditTarget.File(song.fileName)))
    }
}
