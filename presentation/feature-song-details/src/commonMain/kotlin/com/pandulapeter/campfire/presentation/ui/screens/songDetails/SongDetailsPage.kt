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

import com.pandulapeter.campfire.presentation.ui.notation.NotationChordSpelling
import com.pandulapeter.campfire.presentation.mapper.toPreferFlats
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.DockContent
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.DockTempo
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.ReadingWindow
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.RowSnapFlingBehavior
import com.pandulapeter.campfire.presentation.ui.songView.LocalSongChange
import com.pandulapeter.campfire.presentation.ui.songView.LocalGridBacking
import com.pandulapeter.campfire.presentation.ui.songView.LocalSongTimingPicks
import com.pandulapeter.campfire.presentation.ui.songView.LocalTuneNotesHeard
import com.pandulapeter.campfire.presentation.ui.songView.LocalTunesPending
import com.pandulapeter.campfire.presentation.ui.songView.LocalTapsStepSong
import com.pandulapeter.campfire.presentation.ui.songView.SectionMotion
import com.pandulapeter.campfire.presentation.ui.songView.SongChange
import com.pandulapeter.campfire.presentation.ui.songView.SongLyrics
import com.pandulapeter.campfire.presentation.ui.songView.SongModelBuild
import com.pandulapeter.campfire.presentation.ui.songView.rememberSongLyricsModel
import com.pandulapeter.campfire.presentation.ui.songView.firstSection.SongPlayingControls
import com.pandulapeter.campfire.presentation.ui.songView.firstSection.SongMetronomeTool
import com.pandulapeter.campfire.presentation.ui.songView.model.ChordDiagrams
import com.pandulapeter.campfire.presentation.ui.songView.model.ScaleSuggestions
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsInputs
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsModel
import com.pandulapeter.campfire.presentation.ui.songView.model.buildsModelInPlace
import com.pandulapeter.campfire.presentation.ui.songView.model.prepareSongLyrics
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_error
import com.pandulapeter.campfire.presentation.resources.ic_songs
import com.pandulapeter.campfire.presentation.resources.retry
import com.pandulapeter.campfire.presentation.resources.song_details_empty
import com.pandulapeter.campfire.presentation.resources.song_details_no_data
import com.pandulapeter.campfire.presentation.resources.song_details_no_data_hint
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.ui.components.DelayedLoadingIndicator
import com.pandulapeter.campfire.presentation.ui.components.EDGE_FADE_SIZE
import com.pandulapeter.campfire.presentation.ui.components.EmptyState
import com.pandulapeter.campfire.presentation.ui.components.EmptyStateAction
import com.pandulapeter.campfire.presentation.ui.pictures.LocalMissingImageActions
import com.pandulapeter.campfire.presentation.ui.pictures.MissingImageActions
import com.pandulapeter.campfire.presentation.ui.pictures.rememberSongImageSizes
import com.pandulapeter.campfire.presentation.ui.playing.ShapeNames
import com.pandulapeter.campfire.presentation.ui.playing.shownSongOf
import com.pandulapeter.campfire.presentation.ui.playing.songReadingOf
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.songLayout.rememberDefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.tabs.TabReading
import com.pandulapeter.campfire.presentation.ui.tabs.abcTablature
import org.jetbrains.compose.resources.painterResource
import com.pandulapeter.campfire.presentation.ui.songBacking.SongPageBacking
import com.pandulapeter.campfire.presentation.ui.songBacking.rememberGridBacking
import com.pandulapeter.campfire.presentation.ui.songBacking.rememberTuneHeard
import com.pandulapeter.campfire.presentation.ui.songBacking.rememberTuneNotesHeard

/**
 * @param text The ChordPro text of the song, null while it is still being read.
 * @param buildsModelInPlace Whether the first rendering of the text is built while composing rather than in the
 *   background, see [buildsModelInPlace] and [rememberSongLyricsModel].
 * @param modelBuild Where the model is taken from when it was built before, and kept once built, see [SongModelBuild].
 * @param isViewportSettled Whether the dock under or beside the pager is at rest, read while
 *   composing: the grid is decided against the height and the width the page has then, see [settledSize].
 * @param followsViewport Whether the page follows the viewport's height frame by frame: the page being read and the one
 *   a swipe is heading to; the others keep the height it last rested at, see [pageViewportHeight].
 * @param hasFailed Whether the file could not be read. The page then offers a retry rather than a loading indicator
 *   that has nothing left to wait for.
 * @param scrollState Owned by the pager rather than by the page, so that the arrow keys can reach the scroll of the
 *   song being read, and so that a page keeps where it was left while its text is loaded again.
 * @param tempoOverride The tempo the song plays at here where that is not its own, which the tempo line then shows,
 *   the way the key chip shows the transposed key, so that the page never contradicts the metronome.
 * @param transposition The semitones the file's chords are moved by to the ones that sound, the capo played counted
 *   in (`SongPlayback.soundingTransposition`): what the dock's diagrams and scales are read from, and the page's names
 *   too unless [shapeNames] names the shapes instead.
 * @param tabCapo How many of [transposition]'s semitones a tab's frets are not moved by, see `SongPlayback.tabCapoFor`.
 * @param capoOverride The fret this setlist (or this device) capos the song at where that is not its own, shown the
 *   same way as [tempoOverride].
 * @param isCapoShown False where the key chip leaves the capo out (`SongPlayback.isCapoShownFor`).
 * @param shapeCapo The fret the dock's diagrams' shapes are fingered above (`SongPlayback.shapeCapoFor`), none on the
 *   keyboard.
 * @param shapeNames How the page names its chords where they are the shapes fingered above the capo, see [ShapeNames];
 *   null where it names what sounds.
 * @param inferredChordsKey The key the song's chords were found in (`InferredSongKeys`) for a file that names none, in the
 *   standard notation and in the frame of the chords `SongRenderer.transposedSong` gives (`SongRenderer.movedKey`): what a numbering
 *   counts them from, the dock's diagrams' and scales' names included.
 * @param inferredKey The sounding key the song's chords were found in (`InferredSongKeys`), named by read only mode's key chip
 *   for a file that names none; null where the playing controls are drawn, which name it themselves.
 * @param playingControls What sets the key, the capo, the tempo and the time signature from the dock, null in read only
 *   mode, see [SongPlayingControls].
 * @param metronomeTool What the dock's tempo chip says and opens, in read only mode too, see [SongMetronomeTool]; null in a
 *   preview, which has no click, so its timing lines have no buttons either.
 * @param shouldShowTempo False with the metronome switched off, which takes the tempo and the time signature off the page,
 *   the changes of them further down included.
 * @param fontScale Read where the lyrics are built rather than passed as a value: a pinch changes it on every frame,
 *   and read here it invalidates only this page's content rather than the screen and the pager around it.
 * @param lineSpacing What the height of the song's lines is multiplied by, the reader's Line spacing (`LineSpacing`).
 * @param timings Where the reader is headed in the song, and who is told of the stretch of it that is in, see [SongPageTimings].
 * @param chordDiagrams What the song's diagrams in the dock are drawn with, null where it has none.
 * @param tabs Who the song's tabs are chosen for and moved to, null until the preferences are read.
 * @param showsDegrees Whether the model names each chord's step of the key it stands on.
 * @param isContinuous Whether the song is laid out in one column that scrolls by itself (`SongLayout.CONTINUOUS`) rather
 *   than in pages: neither measured against the screen nor padded to it, and cut into a piece a line, so that its rows
 *   say where every line is, which is what it is timed by (see `autoScroll.AutoScrollTrack`).
 * @param turnsByColumn Whether a song in pages is turned a column at a time (`PageTurn.COLUMN`): set as a strip that
 *   scrolls sideways wherever it is stepped through, see [songPageScroll], and stepped by a row of buttons along the
 *   bottom ([StepControls]) rather than a column of them at the end edge, whose room it leaves under it instead.
 * @param missingImageActions Picks and stores a picture the song names but the library lacks, see [LocalMissingImageActions].
 * @param header What stands over the song's first line and scrolls away with it (`SongLyrics`' header), null for nothing.
 * @param onDockContent Handed what the dock draws for this song (its playing controls, diagrams, and scale chips, which
 *   are not part of the song on this screen) whenever it changes, see [DockContent].
 */
@Composable
internal fun SongDetailsPage(
    modifier: Modifier = Modifier,
    song: Song,
    scrollState: ScrollState,
    flingBehavior: RowSnapFlingBehavior,
    text: String?,
    buildsModelInPlace: Boolean,
    modelBuild: SongModelBuild,
    isViewportSettled: () -> Boolean,
    followsViewport: Boolean,
    hasFailed: Boolean,
    transposition: Int,
    tabCapo: Int,
    tempoOverride: Int?,
    capoOverride: Int?,
    isCapoShown: Boolean,
    shapeCapo: Int,
    shapeNames: ShapeNames?,
    inferredChordsKey: String?,
    inferredKey: String?,
    playingControls: SongPlayingControls?,
    metronomeTool: SongMetronomeTool?,
    shouldShowChords: Boolean,
    shouldShowTempo: Boolean,
    shouldNumberSections: Boolean,
    fontScale: () -> Float,
    lineSpacing: Float,
    keepsStepButtonInset: Boolean,
    foldedSections: Set<String>,
    onFoldToggled: ((key: String) -> Unit)?,
    headsUnnamedSections: Boolean,
    chordSpelling: UserPreferences.ChordSpelling,
    settledWidth: Dp,
    contentPadding: PaddingValues,
    songRenderer: SongRenderer,
    onRetry: () -> Unit,
    timings: SongPageTimings,
    chordDiagrams: ChordDiagrams?,
    scaleSuggestions: ScaleSuggestions?,
    tabs: TabReading?,
    showsDegrees: Boolean,
    isContinuous: Boolean,
    turnsByColumn: Boolean,
    missingImageActions: MissingImageActions?,
    backing: SongPageBacking?,
    header: (@Composable () -> Unit)?,
    onDockContent: (DockContent) -> Unit,
) = AnimatedContent(
    modifier = modifier.fillMaxSize(),
    targetState = text,
    transitionSpec = { fadeIn() togetherWith fadeOut() },
    contentKey = { it != null },
) { songText ->
    if (songText == null) {
        SongTextMissing(hasFailed = hasFailed, contentPadding = contentPadding, onRetry = onRetry, onFailed = flingBehavior::onNothingPlaced)
    } else {
        val layoutDirection = LocalLayoutDirection.current
        val labels = rememberDefaultSectionLabels(shouldNumberSections)
        val lyricsInputs = SongLyricsInputs(
            text = songText,
            transposition = transposition,
            tabCapo = tabCapo,
            spelling = chordSpelling,
            shouldShowChords = shouldShowChords,
            labels = labels,
            tempoOverride = tempoOverride,
            capoOverride = capoOverride,
            isCapoShown = isCapoShown,
            shapeCapo = shapeCapo,
            shapeNames = shapeNames,
            inferredChordsKey = inferredChordsKey,
            inferredKey = inferredKey,
            showsTiming = shouldShowTempo,
            chordTuning = chordDiagrams?.tuning,
            tabs = tabs,
            suggestsScales = scaleSuggestions != null,
            showsDegrees = showsDegrees,
            imageSizes = rememberSongImageSizes(songText),
            tunes = backing?.tunes.orEmpty(),
        )
        val built = rememberSongLyricsModel(inputs = lyricsInputs, buildsInPlace = buildsModelInPlace, build = modelBuild) { inputs, searchesShapes ->
            buildSongLyrics(songRenderer, inputs, searchesShapes)
        }
        if (built == null) {
            // A page beside the one being read whose first rendering is still being built in the background. Nobody is
            // looking at it, so it appears in one frame once it is there, the way data arriving does.
            CenteredInPage(contentPadding) { DelayedLoadingIndicator() }
            return@AnimatedContent
        }
        val songChange = remember { SongChange() }
        val frame = rememberStagedSongFrame(
            frame = SongFrame(
                model = built.second,
                playingControls = playingControls,
                chordDiagrams = chordDiagrams,
                scaleSuggestions = scaleSuggestions,
                shouldShowTempo = shouldShowTempo,
                foldedSections = foldedSections,
                onFoldToggled = onFoldToggled,
                headsUnnamedSections = headsUnnamedSections,
            ),
            shouldShowChords = shouldShowChords,
            showsDegrees = showsDegrees,
            chordSpelling = chordSpelling,
            shouldNumberSections = shouldNumberSections,
            isModelBuilt = built.first == lyricsInputs,
            change = songChange,
        )
        val model = frame.model
        SideEffect { onDockContent(frame.dockContent(metronomeTool)) }
        if (model.song.blocks.isEmpty()) {
            SongEmpty(contentPadding, onShown = flingBehavior::onNothingPlaced)
            return@AnimatedContent
        }
        val topPadding = contentPadding.calculateTopPadding() + PAGE_TOP_PADDING
        val topPaddingPx = with(LocalDensity.current) { topPadding.roundToPx() }
        LaunchedEffect(flingBehavior) { flingBehavior.keepReaderInPlace() }
        val isAcross = rememberIsAcross(flingBehavior, turnsByColumn = turnsByColumn)
        val gridBacking = rememberGridBacking(backing, model.backingPlays).also { BackingFollowEffect(it, rememberTuneHeard(it, model.backingPlays), scrollState, flingBehavior, isContinuous) }
        val timingPicks = rememberSongTimingPicks(model, flingBehavior, scrollState, isContinuous, timings, gridBacking, rememberTuneHeard(gridBacking, model.backingPlays))
        val bottomPadding = contentPadding.calculateBottomPadding() + PAGE_BOTTOM_PADDING + if (turnsByColumn) STEP_ROW_HEIGHT else 0.dp
        // The lyrics scroll, so they need to be told from the outside how much room there is for them without
        // scrolling: that is what decides how many columns they are flowed into.
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val currentFontScale = fontScale()
            // The grid is decided against the height the page has with the dock at rest, since every pixel it moves
            // would otherwise search it again, on all three composed pages; the rows are still padded to the live
            // height, so what is on screen follows the dock frame by frame. Reading whether it is at rest is what
            // recomposes this once it comes to rest.
            val settled = remember { SettledViewport(maxHeight, maxOf(settledWidth, maxWidth)) }
            settled.height = settledSize(previous = settled.height, live = maxHeight, isSettled = isViewportSettled())
            // The pages beside the one being read are off screen, so they keep the height the viewport last rested at
            // rather than laying themselves out again on every frame of it moving.
            val viewportHeight = pageViewportHeight(live = maxHeight, settled = settled.height, followsViewport = followsViewport)
            // A single change - a window maximised, a stepper tapped - springs the sections to their new place; a burst
            // of them, from a pinch or a window edge being dragged, is followed, gliding only over the grid's jumps. The
            // viewport's height is one of them, since every row is padded to it: a bottom edge dragged and the dock
            // growing or shrinking under the pager are bursts of height changes alike, and the grid they settle into
            // glides too.
            val isChangingContinuously = rememberContinuousChange(maxWidth, viewportHeight, currentFontScale)
            // Of those bursts only a pinch resizes the playing controls on every frame; the others leave them their sizes,
            // so they still travel where one of them rearranges them.
            val isTextScaling = rememberContinuousChange(currentFontScale)
            val density = LocalDensity.current
            // Computed here rather than in onRowsPlaced, which would otherwise read the constraints of this scope and be a
            // new lambda on every frame of the height, recomposing the lyrics of a page that does not follow it.
            val viewport = with(density) { scrolledViewport(width = maxWidth.roundToPx(), height = viewportHeight.roundToPx(), isAcross = isAcross) }
            // Both are read through a state rather than captured, since a lambda capturing the value itself is a new one
            // on every frame of the height changing: only then does the song skip being composed again on those frames,
            // the layout reading the live height where it measures and the rows reading the viewport as they are placed.
            val latestViewport by rememberUpdatedState(viewport)
            val liveViewportHeight by rememberUpdatedState(viewportHeight)
            val lyricsLineHeight = MaterialTheme.typography.bodyLarge.lineHeight * currentFontScale * lineSpacing
            val readingWindow = with(density) { readingWindowOf(bottomPadding = bottomPadding, lyricsLineHeight = lyricsLineHeight) }
            // Read by both the padding and the width the song is handed, so the two can never drift apart. The pages fill
            // the screen, so whatever the screen is still missing this layout is missing too: the width at rest is taken
            // once, rather than a difference added back to a width that changes on every frame of a transition.
            val startPadding = contentPadding.calculateStartPadding(layoutDirection) + PAGE_HORIZONTAL_PADDING
            val endPadding = contentPadding.calculateEndPadding(layoutDirection) + PAGE_HORIZONTAL_PADDING
            SideEffect { flingBehavior.readingWindow = if (isAcross) readingWindow.across(with(density) { (startPadding + endPadding).roundToPx() }) else readingWindow }
            val settledPageWidth = settledSize(previous = settled.width, live = maxOf(settledWidth, maxWidth), isSettled = isViewportSettled()).also { settled.width = it }
            // Only one column scrolls on through the bottom inset; in a setlist the pager bar stands over it instead.
            val bottomInset = if (isContinuous) contentPadding.calculateBottomPadding() else 0.dp
            CompositionLocalProvider(LocalSongChange provides songChange, LocalMissingImageActions provides missingImageActions, LocalTapsStepSong provides true, LocalGridBacking provides gridBacking, LocalTunesPending provides areTunesPending(backing, model), LocalSongTimingPicks provides timingPicks.takeIf { metronomeTool != null }, LocalTuneNotesHeard provides rememberTuneNotesHeard(gridBacking, model.backingPlays?.tunes.orEmpty(), model.backingPlays?.tuneTexts.orEmpty())) {
                SongLyrics(
                    modifier = Modifier
                        .fillMaxSize()
                        .songPageScroll(scrollState, flingBehavior, isAcross, model.textDirection, startPadding, endPadding, bottomInset)
                        .padding(start = startPadding, end = endPadding, top = topPadding, bottom = bottomPadding),
                    model = model,
                    availableWidth = settledPageWidth - startPadding - endPadding,
                    availableHeight = if (isContinuous) Dp.Unspecified else settled.height - topPadding - bottomPadding,
                    extraWidth = settledPageWidth - maxWidth,
                    sectionMotion = if (isChangingContinuously) SectionMotion.GLIDE else SectionMotion.SPRING,
                    isTextScaling = isTextScaling,
                    fontScale = currentFontScale,
                    lineSpacing = lineSpacing,
                    foldedSections = frame.foldedSections,
                    onFoldToggled = frame.onFoldToggled,
                    headsUnnamedSections = frame.headsUnnamedSections,
                    // The padding is inside the scroll, so a row is at the top of the viewport once the song is scrolled by
                    // its position plus the padding above it - all but the first, which is read at the top of the song.
                    onRowsPlaced = { rows ->
                        flingBehavior.onRowsPlaced(
                            placedRows = rows.belowPadding(topPaddingPx),
                            viewport = latestViewport,
                        )
                    },
                    rowViewportHeight = if (isContinuous) NO_ROW_VIEWPORT else { { liveViewportHeight } },
                    rowViewportTopPadding = topPadding,
                    rowViewportBottomPadding = bottomPadding,
                    // The buttons are as far from the end of the screen as the text is, so the text only has to leave
                    // them their own width and a gap, and none where they are a row, which the bottom padding leaves room for.
                    stepButtonInset = if (turnsByColumn) 0.dp else STEP_BUTTON_SIZE + STEP_BUTTON_GAP,
                    // The controls of the scroll are in the step buttons' column whatever the song.
                    keepsStepButtonInset = keepsStepButtonInset || isContinuous,
                    canCutSections = true,
                    isSingleColumn = isContinuous,
                    turnsByColumn = turnsByColumn,
                    viewportWidth = if (turnsByColumn) maxWidth - startPadding - endPadding else Dp.Unspecified,
                    chordDiagrams = frame.chordDiagrams,
                    header = header,
                )
            }
        }
    }
}

/** What the dock draws for the song this frame shows, with the tempo chip of [metronomeTool]. */
private fun SongFrame.dockContent(metronomeTool: SongMetronomeTool?) = DockContent(
    model = model,
    playingControls = playingControls,
    tempo = metronomeTool?.takeIf { shouldShowTempo }?.let { tool ->
        DockTempo(bpm = tool.bpm, control = playingControls?.tempo, onClick = tool.onTempoClicked)
    },
    chordDiagrams = chordDiagrams,
    scaleSuggestions = scaleSuggestions,
)

/** Where a step leaves the song's lines on a page that ends [bottomPadding] above the screen's bottom. */
private fun Density.readingWindowOf(bottomPadding: Dp, lyricsLineHeight: TextUnit) = ReadingWindow(
    top = EDGE_FADE_SIZE.roundToPx(),
    bottom = (bottomPadding - PAGE_BOTTOM_PADDING).roundToPx(),
    end = PAGE_BOTTOM_PADDING.roundToPx(),
    // A chorded line is a line of chords over a line of lyrics, and it is the last of those that the eye looks for at the
    // top of the next page.
    overlap = lyricsLineHeight.roundToPx() * 2,
)

/**
 * A song whose file exists and could be read but has nothing in it yet: a newly created song, typically. Drawn without a
 * scroll, it says so through [onShown], so that a scroll played onto it ends rather than waits for a layout.
 */
@Composable
private fun SongEmpty(contentPadding: PaddingValues, onShown: () -> Unit) = CenteredInPage(contentPadding) {
    SideEffect { onShown() }
    EmptyState(
        icon = painterResource(Res.drawable.ic_songs),
        title = stringResource(Res.string.song_details_empty),
    )
}

/**
 * A page whose song is not read yet: loading, or, where reading it has [hasFailed], an error offering to try again. Once
 * failed nothing is laid out until Retry, which it says through [onFailed], so that a scroll played onto it ends rather
 * than waits.
 */
@Composable
private fun SongTextMissing(hasFailed: Boolean, contentPadding: PaddingValues, onRetry: () -> Unit, onFailed: () -> Unit) = CenteredInPage(contentPadding) {
    if (hasFailed) {
        SideEffect { onFailed() }
        EmptyState(
            icon = painterResource(Res.drawable.ic_error),
            title = stringResource(Res.string.song_details_no_data),
            hint = stringResource(Res.string.song_details_no_data_hint),
            actions = listOf(EmptyStateAction(text = stringResource(Res.string.retry), onClick = onRetry)),
        )
    } else {
        DelayedLoadingIndicator()
    }
}

/** Whether [backing]'s tunes are still to be heard, or heard but not yet in the plays of the [model] on screen. */
private fun areTunesPending(backing: SongPageBacking?, model: SongLyricsModel) =
    backing != null && (backing.areTunesPending || (backing.tunes.isNotEmpty() && model.backingPlays?.tunes != backing.tunes))

/** The model of the song [inputs] give, as [SongDetailsPage] builds it, see [rememberSongLyricsModel]. */
private fun buildSongLyrics(songRenderer: SongRenderer, inputs: SongLyricsInputs, searchesShapes: Boolean): SongLyricsModel {
    // The scales are read from the song as its file capos it, the capo saying only which shapes the file is written
    // in; the page names the capo it is played at.
    val reading = songRenderer.songReadingOf(inputs.text, inputs.transposition, inputs.tabCapo, inputs.spelling, inputs.tabs, inputs.shapeNames, inputs.inferredChordsKey)
    return prepareSongLyrics(
        song = songRenderer.shownSongOf(reading, inputs.spelling, inputs.tempoOverride, inputs.capoOverride, inputs.inferredKey),
        standardSong = reading.transposed,
        namedSong = reading.named,
        nameCapo = reading.nameCapo,
        namedInferredKey = reading.namedInferredKey,
        shapesKey = reading.shapeNames?.shapesKey,
        inferredKey = inputs.inferredChordsKey,
        shapeCapo = inputs.shapeCapo,
        shouldShowChords = inputs.shouldShowChords,
        isCapoShown = inputs.isCapoShown,
        labels = inputs.labels,
        showsTiming = inputs.showsTiming,
        chordTuning = inputs.chordTuning,
        notation = inputs.spelling.notation.toChordNotation(),
        searchesShapes = searchesShapes,
        suggestsScales = inputs.suggestsScales,
        showsDegrees = inputs.showsDegrees,
        notationChords = notationChordsOf(inputs, transpose = reading.named.metadata.transpose, nameCapo = reading.nameCapo),
        imageSizes = inputs.imageSizes,
        backingText = inputs.text,
        backingTabs = inputs.tabs?.player,
        backingTunes = inputs.tunes,
    )
}

/**
 * The viewport a page's rows are placed in, its height the extent of the scroll: across, for a strip scrolled sideways
 * ([isAcross]), so a viewport taller or shorter lays the strip out anew, as a resize would, rather than being followed
 * the way the dock growing under a song read down is.
 */
internal fun scrolledViewport(width: Int, height: Int, isAcross: Boolean) = if (isAcross) IntSize(height, width) else IntSize(width, height)

/**
 * The height or the width a page's grid is decided against: the [live] one while the viewport is settled, the [previous]
 * one otherwise, so that the dock's rows growing or its side panel sliding in lay the song out once, at their rest.
 */
internal fun settledSize(previous: Dp, live: Dp, isSettled: Boolean) = if (isSettled) live else previous

/** The height a page pads its rows to: the [live] one where it [followsViewport], the [settled] one otherwise. */
internal fun pageViewportHeight(live: Dp, settled: Dp, followsViewport: Boolean) = if (followsViewport) live else settled

/**
 * The page's height and the width its grid was decided against when the viewport was last at rest. Not state: it is
 * written while composing, and that composition is the one that reads it.
 */
private class SettledViewport(var height: Dp, var width: Dp)

/** As far above the bottom of the pages as the step buttons are, so the song ends where the bottom button does. */
private val PAGE_BOTTOM_PADDING = STEP_BUTTON_EDGE_MARGIN

/** The page's room with [content] centred in it: what stands in for a song that has nothing to show yet, or ever. */
@Composable
private fun CenteredInPage(contentPadding: PaddingValues, content: @Composable () -> Unit) = Box(
    modifier = Modifier.fillMaxSize().padding(contentPadding),
    contentAlignment = Alignment.Center,
) {
    content()
}

/** What a song in one column pads its rows to: nothing, since it is not read a row at a time. */
private val NO_ROW_VIEWPORT = { Dp.Unspecified }

/**
 * How the page's sheet music is moved, its chords named, and its tabs fretted for [inputs]: by the file's [transpose]
 * and the reader's transposition, named [nameCapo] below what sounds, as the lyrics' chords are.
 */
private fun notationChordsOf(inputs: SongLyricsInputs, transpose: Int, nameCapo: Int) = NotationChordSpelling(
    semitones = transpose + inputs.transposition,
    preferFlats = inputs.spelling.accidentals.toPreferFlats(),
    notation = inputs.spelling.notation.toChordNotation(),
    nameCapo = nameCapo,
    tablature = inputs.tabs?.abcTablature(capo = inputs.tabCapo),
)
