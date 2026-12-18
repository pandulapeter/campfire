/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll.SongAutoScroller
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.DockContent
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.SongDockState
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.SongStepper
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.rememberRowSnapFlingBehavior
import com.pandulapeter.campfire.presentation.ui.songView.firstSection.SongPlayingControls
import com.pandulapeter.campfire.presentation.ui.songView.firstSection.rememberSongPlayingControls
import com.pandulapeter.campfire.presentation.ui.songView.firstSection.SongMetronomeTool
import com.pandulapeter.campfire.presentation.ui.songView.model.ChordDiagrams
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsModelCache
import com.pandulapeter.campfire.presentation.ui.songView.model.buildsModelInPlace
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.preferences.LineSpacing
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.ui.state.SongSections
import com.pandulapeter.campfire.presentation.ui.songView.model.ScaleSuggestions
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.fontScale.FontScaleController
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverrides
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.fontScale.fontScaleGestures
import com.pandulapeter.campfire.presentation.ui.metronome.SongTiming
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.components.bounceScrollableContent
import com.pandulapeter.campfire.presentation.ui.playing.isCapoShownFor
import com.pandulapeter.campfire.presentation.ui.playing.shapeCapoFor
import com.pandulapeter.campfire.presentation.ui.playing.shapeNamesOf
import com.pandulapeter.campfire.presentation.ui.playing.soundingTransposition
import com.pandulapeter.campfire.presentation.ui.playing.songPlaybackOf
import com.pandulapeter.campfire.presentation.ui.playing.tabCapoFor
import com.pandulapeter.campfire.presentation.ui.tabs.rememberReaderText
import com.pandulapeter.campfire.presentation.ui.tabs.rememberTabReading
import com.pandulapeter.campfire.presentation.ui.songBacking.SongPageBacking
import com.pandulapeter.campfire.presentation.ui.songBacking.rememberPlayableTunes

/**
 * The pages of [SongDetailsPager], one song each, with the one beside the current page on either side composed ahead of
 * time. What only the pages read is collected here, so that it is still read only inside the page that uses it.
 *
 * @param importPreview Set where the pages are a preview's, whose texts and folds are its own rather than the library's
 *   and the preferences', and which has no tempo chip, since it has no metronome to show.
 * @param pageKey What the pager keys a song's page by, see [rememberPageKeys].
 * @param pageScrollStates The scroll of every page that is composed, by page, which a step back from the top of a song
 *   puts at the end of the one before it.
 * @param onCurrentPage Handed the scroll, the stepper, and the scroller of the page being read, which the keys, the
 *   step buttons, and the controls of a song that scrolls by itself drive.
 * @param dock Handed what it draws for every page that is composed ([DockContent]) and the page's stepper, by page.
 */
@Composable
internal fun SongPages(
    songTextStore: SongTextStore,
    lyricsModels: SongLyricsModelCache,
    overrides: PlayingOverrides,
    preferencesController: PreferencesController,
    fontScaleController: FontScaleController,
    songRenderer: SongRenderer,
    dialogHost: DialogHost,
    destination: CampfireDestination.SongDetails,
    importPreview: ImportPreviewState?,
    pageKey: (Song) -> String,
    songs: List<Song>,
    pagerState: PagerState,
    pageScrollStates: SnapshotStateMap<Int, ScrollState>,
    dock: SongDockState,
    songTimings: SnapshotStateMap<String, SongTiming>,
    isReadOnly: Boolean,
    chordSpelling: UserPreferences.ChordSpelling,
    shouldShowChords: Boolean,
    isMetronomeEnabled: Boolean,
    canPage: Boolean,
    settledWidth: Dp,
    pageContentPadding: PaddingValues,
    chordDiagrams: ChordDiagrams?,
    isViewportSettled: () -> Boolean,
    onCurrentPage: (ScrollState, SongStepper, SongAutoScroller) -> Unit,
) {
    val songTexts by songTextStore.songTexts.collectAsStateWithLifecycle()
    val failedSongFileNames by songTextStore.failedSongFileNames.collectAsStateWithLifecycle()
    val inferredKeys by songTextStore.inferredKeys.keys.collectAsStateWithLifecycle()
    val playingOverrides by overrides.playingOverrides.collectAsStateWithLifecycle()
    val userPreferences by preferencesController.userPreferences.collectAsStateWithLifecycle()
    val isPerformanceModeEnabled by preferencesController.isPerformanceModeEnabled.collectAsStateWithLifecycle()
    // A chord's sheet picks the shape every song is drawn with, which read only mode leaves alone. A preview is read only
    // only so that nothing writes to a song file that is not there yet, so its diagrams open their sheets.
    val canPickChordShapes = !isPerformanceModeEnabled && (importPreview != null || !isReadOnly)
    val tabs = rememberTabReading(userPreferences)
    val modelBuild = rememberSongModelBuild(lyricsModels.takeIf { importPreview == null }, pagerState)
    val showsDegrees = SongSections.of(userPreferences).areDegreesShown
    val scaleSuggestions = rememberScaleSuggestions(dialogHost = dialogHost, userPreferences = userPreferences)
    val isContinuous = userPreferences?.songLayout == SongLayout.CONTINUOUS
    SettleFontScaleOnSwipe(pagerState, fontScaleController)
    HorizontalPager(
        modifier = Modifier.bounceScrollableContent(pagerState, Orientation.Horizontal)
            .fillMaxSize()
            .fontScaleGestures(fontScale = { fontScaleController.fontScale }, onFontScaleChanged = fontScaleController::setFontScale),
        state = pagerState,
        key = { songs.pageKeyAt(it, pageKey) },
        beyondViewportPageCount = 1,
    ) { page ->
        val song = songs.getOrNull(page) ?: return@HorizontalPager
        val scrollState = rememberScrollState()
        val flingBehavior = rememberRowSnapFlingBehavior(scrollState)
        val stepper = remember(scrollState, flingBehavior) { SongStepper(scrollState, flingBehavior) }
        PageRegistrationEffect(page = page, scrollState = scrollState, stepper = stepper, pageScrollStates = pageScrollStates, dock = dock)
        val autoScroller = remember(scrollState, flingBehavior) { SongAutoScroller(scrollState, flingBehavior) }
        SideEffect { flingBehavior.isCapped = !isContinuous }
        if (page == pagerState.currentPage) SideEffect { onCurrentPage(scrollState, stepper, autoScroller) }
        // Only the song being read follows a pinch, and the viewport's height, frame by frame; the pages beside it are
        // composed and laid out too, and take the scale once it has settled, or as soon as the pager starts moving, and
        // the height the viewport last rested at. A swipe makes its page the target, which follows at once.
        val isFollowingGesture = page == pagerState.currentPage || page == pagerState.targetPage
        // Derived, so that a swipe recomposes the page only when the answer flips rather than on every frame.
        val buildsInPlace by remember(pagerState, page) {
            derivedStateOf {
                buildsModelInPlace(
                    page = page,
                    currentPage = pagerState.currentPage,
                    targetPage = pagerState.targetPage,
                    isVisible = pagerState.layoutInfo.visiblePagesInfo.any { it.index == page },
                )
            }
        }
        val text = rememberReaderText(text = importPreview?.texts?.get(song.fileName) ?: songTexts[song.fileName], tabs = tabs)
        val shownText = rememberShownText(text = text, isFollowingGesture = isFollowingGesture, isPagerMoving = pagerState.isScrollInProgress)
        val foldedSections = foldedSectionsOf(song.fileName, importPreview, userPreferences, isPerformanceModeEnabled)
        val toggleFold = rememberFoldToggle(song.fileName, importPreview, preferencesController, isPerformanceModeEnabled || userPreferences?.areFoldButtonsShown == false)
        val playback = songPlaybackOf(song = song, setlistFileName = destination.setlistFileName, overrides = playingOverrides)
        val shapeCapo = playback.shapeCapoFor(userPreferences)
        val tempo = playback.tempo
        val timings = rememberSongPageTimings(song, tempo.bpm, songTimings, stepper, autoScroller)
        SongDetailsPage(
            // Chords and annotations are drawn rather than measured, so this is what keeps anything a line
            // draws past its end off the page of the next song. The page's own padding holds the cards'
            // shadows, the header pills and the fade, so nothing that belongs to it is cut.
            modifier = Modifier.clipToBounds(),
            song = song,
            scrollState = scrollState,
            flingBehavior = flingBehavior,
            text = shownText,
            followsViewport = isFollowingGesture,
            buildsModelInPlace = buildsInPlace,
            modelBuild = modelBuild,
            isViewportSettled = isViewportSettled,
            hasFailed = song.fileName in failedSongFileNames,
            transposition = playback.soundingTransposition,
            tabCapo = playback.tabCapoFor(userPreferences),
            tempoOverride = tempo.takeUnless { it.isDefault }?.bpm,
            // The keyboard names the capo too where it raises the pitch for every instrument, so a pianist reads why the key
            // moved; where the reader keeps the key it moves nothing, and is left out.
            capoOverride = playback.capo.takeUnless { it.isDefault }?.fret,
            isCapoShown = playback.isCapoShownFor(userPreferences),
            shapeCapo = shapeCapo,
            shapeNames = songRenderer.shapeNamesOf(
                song = song,
                playback = playback,
                preferences = userPreferences,
                spelling = chordSpelling,
                inferredKey = inferredKeys[song.fileName],
            ),
            // A numbering counts a song naming no key from it.
            inferredChordsKey = inferredKeys[song.fileName]?.takeIf { song.key.isNullOrBlank() }?.let {
                songRenderer.movedKey(inferredKey = it, transposition = playback.soundingTransposition, spelling = chordSpelling)
            },
            // Only read only mode's key chip needs it, as the playing controls name the key otherwise.
            inferredKey = inferredKeys[song.fileName]?.takeIf { isReadOnly && song.key.isNullOrBlank() }?.let {
                songRenderer.renderKey(key = it, transpose = 0, transposition = playback.soundingTransposition, spelling = chordSpelling)
            },
            playingControls = rememberPagePlayingControls(
                overrides = overrides,
                songRenderer = songRenderer,
                dialogHost = dialogHost,
                song = song,
                setlistFileName = destination.setlistFileName,
                playback = playback,
                userPreferences = userPreferences,
                chordSpelling = chordSpelling,
                isReadOnly = isReadOnly,
                shouldShowChords = shouldShowChords,
                shouldShowTempo = isMetronomeEnabled,
                inferredKey = inferredKeys[song.fileName],
            ),
            metronomeTool = rememberPageMetronomeTool(
                dialogHost = dialogHost,
                        song = song,
                setlistFileName = destination.setlistFileName,
                // The stretch the page is in, a later {tempo} included, as the click plays it.
                bpm = songTimings[song.fileName]?.bpm ?: tempo.bpm,
                isReadOnly = isReadOnly,
                isMetronomeEnabled = isMetronomeEnabled,
                            ).takeIf { importPreview == null },
            shouldShowChords = shouldShowChords,
            shouldShowTempo = isMetronomeEnabled,
            shouldNumberSections = userPreferences?.shouldNumberSections == true,
            fontScale = { if (isFollowingGesture) fontScaleController.fontScale else fontScaleController.settledFontScale },
            lineSpacing = LineSpacing.scaleOf(userPreferences?.lineSpacing ?: 0),
            // A setlist's step buttons, and the backing's floating one, stand beside every song, whether it scrolls or not.
            keepsStepButtonInset = canPage || dock.rows.isBackingButtonFloating,
            // One set per song, wherever it is opened from: folding is how this reader reads it, not how the
            // setlist has the band play it.
            foldedSections = foldedSections,
            onFoldToggled = toggleFold,
            chordSpelling = chordSpelling,
            settledWidth = settledWidth,
            contentPadding = pageContentPadding,
            songRenderer = songRenderer,
            onRetry = { songTextStore.loadSongContent(song.fileName) },
            timings = timings,
            chordDiagrams = rememberPageChordDiagrams(
                chordDiagrams = chordDiagrams,
                song = song,
                setlistFileName = destination.setlistFileName,
                canPickChordShapes = canPickChordShapes,
                previewText = text.takeIf { importPreview != null },
                dialogHost = dialogHost,
            ),
            tabs = tabs,
            showsDegrees = showsDegrees,
            isContinuous = isContinuous,
            turnsByColumn = !isContinuous && userPreferences?.pageTurn == PageTurn.COLUMN,
            missingImageActions = rememberMissingImageActions(songTextStore, dialogHost, song, isWritable = !isReadOnly && importPreview == null),
            scaleSuggestions = remember(scaleSuggestions, shapeCapo) { scaleSuggestions?.copy(capo = shapeCapo) },
            backing = text?.takeIf { importPreview == null }?.let { rememberPageBacking(song.fileName, it, playback, tabs?.player, userPreferences) },
            onDockContent = { content -> if (dock.contents[page] != content) dock.contents[page] = content },
        )
    }
    SongBackingPageEffect(songs = songs, pagerState = pagerState)
}

/**
 * Settles the text size as a swipe starts: a swipe right after a pinch must not hand the song it leaves the size from
 * before the pinch once it stops being the current page, halfway across: the pages beside the one being read take the
 * new size before any of them moves.
 */
@Composable
private fun SettleFontScaleOnSwipe(pagerState: PagerState, fontScaleController: FontScaleController) = LaunchedEffect(pagerState) {
    snapshotFlow { pagerState.isScrollInProgress }.collect { if (it) fontScaleController.settleFontScale() }
}

/**
 * Puts [page]'s [scrollState] in [pageScrollStates] and its [stepper] in the [dock]'s, for as long as the page is
 * composed with them, and takes what the dock draws for it away with it.
 */
@Composable
private fun PageRegistrationEffect(
    page: Int,
    scrollState: ScrollState,
    stepper: SongStepper,
    pageScrollStates: SnapshotStateMap<Int, ScrollState>,
    dock: SongDockState,
) = DisposableEffect(page, scrollState, stepper) {
    pageScrollStates[page] = scrollState
    dock.steppers[page] = stepper
    onDispose {
        if (pageScrollStates[page] === scrollState) pageScrollStates -= page
        if (dock.steppers[page] === stepper) dock.steppers -= page
        dock.contents -= page
    }
}

/**
 * What the tempo chip of [song]'s page says and opens ([SongMetronomeTool]), its Tempo sheet, not in read only mode, whose
 * chip only reads; null with the metronome switched off.
 */
@Composable
private fun rememberPageMetronomeTool(
    dialogHost: DialogHost,
    song: Song,
    setlistFileName: String?,
    bpm: Int,
    isReadOnly: Boolean,
    isMetronomeEnabled: Boolean,
): SongMetronomeTool? {
    val onTempoClicked = remember(dialogHost, song, setlistFileName, isReadOnly) {
        if (isReadOnly) {
            null
        } else {
            {
                println("Dock: tempo chip")
                dialogHost.showDialog(DialogType.Tempo(song = song, setlistFileName = setlistFileName))
            }
        }
    }
    return remember(bpm, isMetronomeEnabled, onTempoClicked) {
        if (isMetronomeEnabled) SongMetronomeTool(bpm = bpm, onTempoClicked = onTempoClicked) else null
    }
}

/**
 * The playing controls of [song]'s page ([rememberSongPlayingControls]), whose key chip opens its Playing sheet; none in
 * read only mode, where the playing values are read rather than set.
 */
@Composable
private fun rememberPagePlayingControls(
    overrides: PlayingOverrides,
    songRenderer: SongRenderer,
    dialogHost: DialogHost,
    song: Song,
    setlistFileName: String?,
    playback: SongPlayback,
    userPreferences: UserPreferences?,
    chordSpelling: UserPreferences.ChordSpelling,
    isReadOnly: Boolean,
    shouldShowChords: Boolean,
    shouldShowTempo: Boolean,
    inferredKey: String?,
): SongPlayingControls? {
    if (isReadOnly) return null
    val onPlayingClicked = remember(dialogHost, song, setlistFileName) {
        {
            println("App bar: key chip")
            dialogHost.showDialog(DialogType.Playing(song = song, setlistFileName = setlistFileName))
        }
    }
    return rememberSongPlayingControls(
        overrides = overrides,
        songRenderer = songRenderer,
        song = song,
        setlistFileName = setlistFileName,
        playback = playback,
        userPreferences = userPreferences,
        chordSpelling = chordSpelling,
        shouldShowChords = shouldShowChords,
        shouldShowTempo = shouldShowTempo,
        inferredKey = inferredKey,
        onPlayingClicked = onPlayingClicked,
    )
}

/**
 * What the diagrams of [song]'s page are drawn with, from the pager's [chordDiagrams]: what they open, a chord's shape
 * sheet only where shapes may be picked ([canPickChordShapes]), and for a preview's page with the text it was drawn from
 * ([previewText]).
 */
@Composable
private fun rememberPageChordDiagrams(
    chordDiagrams: ChordDiagrams?,
    song: Song,
    setlistFileName: String?,
    canPickChordShapes: Boolean,
    previewText: String?,
    dialogHost: DialogHost,
): ChordDiagrams? = remember(chordDiagrams, song.fileName, setlistFileName, canPickChordShapes, previewText) {
    chordDiagrams?.copy(
        onChordClicked = if (!canPickChordShapes) null else {
            { chordName ->
                dialogHost.showDialog(
                    DialogType.ChordShape(
                        song = song,
                        setlistFileName = setlistFileName,
                        chordName = chordName,
                        previewText = previewText,
                    ),
                )
            }
        },
        // Read only mode keeps them: they change this device's preference rather than the song or the setlist.
        onInstrumentClicked = { dialogHost.showDialog(DialogType.Instrument) },
        onTuningClicked = { dialogHost.showDialog(DialogType.Tuning) },
    )
}

/** A page's backing over its [text]: its ABC tunes are performed only where the Backing tracks switch has a backing play at all. */
@Composable
private fun rememberPageBacking(fileName: String, text: String, playback: SongPlayback, tabs: TabPlayer?, userPreferences: UserPreferences?): SongPageBacking {
    val tunes = rememberPlayableTunes(text, isPlayed = userPreferences?.areBackingTracksEnabled != false)
    return SongPageBacking(fileName = fileName, text = text, playback = playback, tabs = tabs, tunes = tunes.tunes, areTunesPending = tunes.isPending)
}

/**
 * What the scale suggestions of every page are drawn with, null where they are off: with the chords, since the scales
 * are read from them, and with the Scale suggestions switch, which the Scales switch takes with it. One for the whole
 * pager, since nothing in it belongs to one song but the capo, which each page puts in.
 */
@Composable
private fun rememberScaleSuggestions(
    dialogHost: DialogHost,
    userPreferences: UserPreferences?,
): ScaleSuggestions? {
    if (!SongSections.of(userPreferences).areScaleSuggestionsShown) return null
    val notation = (userPreferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default).notation.toChordNotation()
    return remember(notation) {
        ScaleSuggestions(
            onScaleClicked = { scaleId, rootName, capo -> dialogHost.showDialog(DialogType.Scale(scaleId = scaleId, rootName = rootName, capo = capo)) },
            notation = notation,
        )
    }
}

/**
 * The keys of the sections folded away on [songFileName]'s page: none in performance mode, which shows every section
 * whole and offers no fold ([foldToggleOf] is not handed on), so nothing can go missing on stage, nor with the fold
 * buttons switched off ([UserPreferences.areFoldButtonsShown]). The folds saved are kept for when either is switched
 * back.
 */
private fun foldedSectionsOf(
    songFileName: String,
    importPreview: ImportPreviewState?,
    userPreferences: UserPreferences?,
    isPerformanceModeEnabled: Boolean,
) = if (isPerformanceModeEnabled || userPreferences?.areFoldButtonsShown == false) {
    emptySet()
} else {
    (importPreview?.folds?.get(songFileName) ?: userPreferences?.foldedSections?.get(songFileName)).orEmpty()
}

/**
 * What folds or unfolds a section of [songFileName]'s page by its key: in memory for a preview, else in the preferences;
 * none where [offersNoFolds] (performance mode, or the fold buttons switched off). Remembered, so that the page is handed the same callback each time the pager recomposes it
 * and can skip.
 */
@Composable
private fun rememberFoldToggle(
    songFileName: String,
    importPreview: ImportPreviewState?,
    preferencesController: PreferencesController,
    offersNoFolds: Boolean,
): ((key: String) -> Unit)? = remember(songFileName, importPreview, preferencesController, offersNoFolds) {
    foldToggleOf(songFileName, importPreview, preferencesController).takeUnless { offersNoFolds }
}

/** What folds or unfolds a section of [songFileName]'s page by its key: in memory for a preview, else in the preferences. */
private fun foldToggleOf(
    songFileName: String,
    importPreview: ImportPreviewState?,
    preferencesController: PreferencesController,
): (key: String) -> Unit = { key ->
    if (importPreview != null) {
        importPreview.toggleFold(pageFileName = songFileName, key = key)
    } else {
        preferencesController.toggleSectionFold(songFileName = songFileName, key = key)
    }
}

/** The pager's state learns of a longer list before the pages are composed with it, and asks for the keys in between. */
private fun List<Song>.pageKeyAt(page: Int, pageKey: (Song) -> Any): Any = getOrNull(page)?.let(pageKey) ?: page
