/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import com.pandulapeter.campfire.presentation.ui.rendering.MAX_CUT_SECTION_COUNT
import com.pandulapeter.campfire.presentation.ui.songView.model.ChordDiagrams
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.hiddenRowsOf
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsModel
import com.pandulapeter.campfire.presentation.ui.songView.model.SongUnits
import com.pandulapeter.campfire.presentation.ui.songView.model.SharedSections
import com.pandulapeter.campfire.presentation.ui.songView.model.UnitContent
import com.pandulapeter.campfire.presentation.ui.songView.model.flatPastWidestOf
import com.pandulapeter.campfire.presentation.ui.songView.model.unitContentsOf
import com.pandulapeter.campfire.presentation.ui.songView.model.cardKeysOf
import com.pandulapeter.campfire.presentation.ui.songView.model.prepareSongLyrics
import com.pandulapeter.campfire.presentation.ui.songView.model.sectionKeysOf
import com.pandulapeter.campfire.presentation.ui.songView.model.unitKeysOf
import com.pandulapeter.campfire.presentation.ui.songView.grid.SectionMeasurements
import com.pandulapeter.campfire.presentation.ui.songView.grid.SectionSizesPool
import com.pandulapeter.campfire.presentation.ui.songView.grid.fitsNarrowColumns
import com.pandulapeter.campfire.presentation.ui.songView.grid.flowLikeAMagazine
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LookaheadScope
import com.pandulapeter.campfire.presentation.ui.notation.appearingOnceEngraved
import com.pandulapeter.campfire.presentation.ui.notation.notationSlotLines
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.presentation.ui.notation.SongNotations
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.songLayout.rememberDefaultSectionLabels

/**
 * Renders the song [model] with the chords displayed above the lyrics, aligned to the syllable they belong to. A model
 * prepared without chords (see [prepareSongLyrics]) renders only the lyrics: the chords are dropped and lines that
 * consisted of nothing but chords (e.g. an intro) are skipped entirely.
 *
 * The song is split into sections (verse, chorus, ...) which are flowed into rows across the columns by
 * [SongSectionsLayout]. Choruses are drawn on a raised card of their own so that they stand out from the surrounding
 * sections. A song that is not read whole in a single row is set like a magazine, its sections running on from one
 * column into the next and from one row into the next, where [canCutSections] allows it, and sections move
 * to their new place when the column count changes (e.g. when a window is resized), see [sectionMotion].
 *
 * @param model The song and its sections, built away from the main thread by [rememberSongLyricsModel].
 * @param availableWidth The width this layout's content has inside the modifier's padding once any transition resizing
 * it has ended, which its tunes are engraved for: known before the first layout, so a tune rendered before is notation
 * on the first frame, and a push that hides a navigation rail engraves once, for the page it settles into.
 * @param availableHeight The height the song can occupy without scrolling; the column count is picked so that it
 * fits into this if it can. It is the height the page has at rest, which may differ from [rowViewportHeight] for the
 * frames an app bar or a panel above it is moving, so that the grid is not searched again on every one of them.
 * @param extraWidth How much wider this layout is going to be once the animation that is currently resizing it has
 * finished (see `SongDetailsScreen`'s settled width). The column count is decided for that final width, so that the
 * sections do not flow into a different number of columns for the duration of a navigation transition and then jump
 * back. While it is not zero the sections also stop springing to their new place: the layout is following a width
 * that changes on every frame, and springing after each of those only makes it lag behind.
 * @param sectionMotion How the sections get to the place a change of the layout gives them, see [SectionMotion].
 * @param isTextScaling Whether the [SectionMotion.GLIDE] is a pinch, which changes the playing controls' sizes on every
 * frame, so that they follow it as the sections do; where it is a window edge being dragged they keep their sizes and
 * only rearrange now and then, and travel to their new places as they do.
 * @param fontScale Multiplier applied to the text sizes (and to the column widths, so that larger text does not get
 * squeezed into narrow columns).
 * @param lineSpacing Multiplier applied to the height of the song's lines of text, the reader's own setting
 * (`LineSpacing`), in song details and on the editor's Visual pane alike.
 * @param foldedSections The keys of the sections, tabs and grids of this song the reader has folded away (see
 * [SongSectionContent]), which are saved per song, and [onFoldToggled] is handed each key a fold toggles to save it.
 * Null where nothing folds: the editor's Visual pane, there to show what is being written, where a section folded on
 * the details screen would hide the lines being typed into it, and performance mode, where nothing may go missing on stage.
 * @param headsUnnamedSections Whether a section the file gives no name keeps its pill where nothing folds: off with
 * Collapsible sections off, where it would be an empty one ([isSectionHeaderShown]).
 * @param onRowsPlaced Handed the rows of the song ([SongRows]: where a scroll comes to rest on each - the
 * bottom edge of the divider above it, so that the divider itself is just out of view - and where its content ends),
 * and the stops the song is stepped through, measured from the top of this composable's content, every time they are
 * placed, where they settle rather than where an animation has got them to. The song details screen snaps its scroll to
 * the rows and steps between the stops.
 * @param rowViewportHeight The height of the viewport the song is scrolled in, where that scroll comes to rest on the
 * dividers between the rows: every row is then followed by empty space down to the bottom of that viewport, so that
 * a scroll resting on a divider shows no row but the one under it, in the middle of the screen, and the last one can be
 * brought to the top like the others. Unspecified where nothing snaps, which is the editor's Visual pane. It is the live
 * height, followed frame by frame, where [availableHeight] waits for the viewport to settle, so it is read only by the
 * layout's measure: handed over as a provider that reads a snapshot state, it is the same lambda on every one of those
 * frames, and the song is measured again on them without being composed again.
 * @param rowViewportTopPadding How much the scroll holds above this composable, which a song that fits the screen
 * leaves above the room it is spread out over.
 * @param rowViewportBottomPadding How much the scroll holds under this composable, which is part of the room the last
 * row needs to be brought to the top of the viewport.
 * @param stepButtonRoom What a song that has to be scrolled leaves to what is drawn over it there, the song details screen's
 * buttons that step through it: at the end edge out of the width it is given, and under the song, where [availableHeight] is
 * already without it and the layout adds it. A song read whole has none of them and takes that room, unless it is kept.
 * None where there are no buttons at all, which is the editor's Visual pane.
 * @param canCutSections Whether a section may be cut into pieces that run on from one column or row into the next, where
 * the song is not read whole in a single row otherwise (see [flowLikeAMagazine]). Off on the editor's Visual pane, which
 * follows every edit, and would move the pieces of a section from column to column as it is typed into.
 * @param isSingleColumn Whether the sections are stacked in one column however wide the window is, the way a phone
 * lays them out. The editor's Visual pane sets it: a run drawn under its part's head is read in the order it is
 * written, as wide as the part over it.
 * @param turnsByColumn Whether a song that is stepped through is set as a strip of columns turned one at a time, which
 * scrolls sideways, a scroll that hands it no width: [viewportWidth] is then the width it is read in.
 */
@Composable
fun SongLyrics(
    modifier: Modifier = Modifier,
    model: SongLyricsModel,
    availableWidth: Dp,
    availableHeight: Dp = Dp.Unspecified,
    extraWidth: Dp = 0.dp,
    sectionMotion: SectionMotion = SectionMotion.SPRING,
    isTextScaling: Boolean = false,
    fontScale: Float = 1f,
    lineSpacing: Float = 1f,
    foldedSections: Set<String> = emptySet(),
    onFoldToggled: ((key: String) -> Unit)? = null,
    headsUnnamedSections: Boolean = true,
    onRowsPlaced: ((SongRows) -> Unit)? = null,
    rowViewportHeight: () -> Dp = { Dp.Unspecified },
    rowViewportTopPadding: Dp = 0.dp,
    rowViewportBottomPadding: Dp = 0.dp,
    stepButtonRoom: StepButtonRoom = StepButtonRoom(),
    canCutSections: Boolean = false,
    isSingleColumn: Boolean = false,
    turnsByColumn: Boolean = false,
    viewportWidth: Dp = Dp.Unspecified,
    chordDiagrams: ChordDiagrams? = null,
) {
    // The fold toggles of the runs inside a section are named by these too, where the file names them nothing.
    val defaultLabels = rememberDefaultSectionLabels()
    val sections = rememberShownSections(model = model, chordDiagrams = chordDiagrams)
    val glideScope = rememberCoroutineScope()
    val sectionGlides = if (sectionMotion == SectionMotion.NONE) null else rememberSectionGlides(glideScope)
    val density = LocalDensity.current
    val foldedRuns = rememberFoldedRuns(foldedSections = foldedSections, scope = glideScope, onFoldToggled = onFoldToggled)
    val screenLayoutDirection = LocalLayoutDirection.current
    val songLayoutDirection = if (model.textDirection == WritingDirection.RIGHT_TO_LEFT) LayoutDirection.Rtl else LayoutDirection.Ltr
    val (sentenceStyle, lyricsStyle, headerStyle, chordStyle, annotationStyle) = rememberSongStyles(fontScale, lineSpacing, songLayoutDirection)
    // App-wide per style set, so a song opened after another at this size finds what that one measured; read here, under
    // the screen's direction rather than the song's, as the measurer always was.
    val textMeasurements = rememberSongTextMeasurements(lyricsStyle, chordStyle, annotationStyle)
    val arrangement = isSingleColumn to turnsByColumn
    val notations = rememberSongLyricsNotations(model, availableWidth, fontScale, hasPartChoices = onFoldToggled != null, arrangement = arrangement, availableHeight = availableHeight)
    val linePictureWidth = density.linePictureWidthOf(lyricsStyle, availableWidth - stepButtonRoom.atEnd - CARD_PADDING * 2)
    // Everything the height of a section depends on apart from its own content and the width it is measured at. Within
    // one of these the sizes of a section are reused by content, so an edit or a transposition only measures the
    // sections it changed. The folds are not one of its keys but part of each chunk's content (UnitContent.foldedKeys),
    // and so is what a tune draws, so a fold or a rendering arriving only measures the chunks it changes again.
    val sectionSizesPool = remember(fontScale, density, textMeasurements, lyricsStyle, headerStyle, defaultLabels, songImageRoomOf(sections, availableHeight, ROW_GAP), linePictureWidth, LocalGridBacking.current != null, headsUnnamedSections, LocalChordsInline.current, LocalChordDistance.current, LocalChordBackgrounds.current) { SectionSizesPool<UnitContent>() }
    val units = rememberSongUnits(sections, foldedSections, canCutSections, notations)
    val sectionMeasurements = rememberSectionMeasurements(units, sections, sectionSizesPool, foldedSections, notations)
    val sectionKeys = remember(sections) { sectionKeysOf(sections) }
    val unitKeys = remember(units, sectionKeys) { unitKeysOf(units, sectionKeys) }
    val cardKeys = remember(units, sectionKeys) { cardKeysOf(units, sectionKeys) }
    val chordSections = sections.filterIsInstance<RenderSection.Chords>()
    val chordLayouts = remember(chordSections, chordStyle, textMeasurements, density, fontScale) {
        chordSections.associateWith { ChordCellLayouts(it.cells, chordStyle, textMeasurements.textMeasurer, density, fontScale) }
    }
    // Only where a fold can be toggled, which the editor's Visual pane cannot.
    val centeringHold = if (onFoldToggled == null) null else rememberColumnCenteringHold(foldedSections)
    // A boolean rather than the width itself, which changes on every frame of a navigation rail animating.
    val isResizing = extraWidth > 0.dp
    val notationArrival = notations.arrival
    val isNotationArriving = rememberIsNotationArriving(notationArrival)
    Column(modifier = if (sectionGlides == null) modifier else modifier.appearingOnceEngraved(notations)) {
        // The song's body is laid out in the song's direction, its columns, sections, and chord diagrams too; the first
        // section's controls are the screen's, and SongSectionItem gives them back its direction.
        CompositionLocalProvider(LocalLayoutDirection provides songLayoutDirection, LocalSongImageRoom provides songImageRoomOf(sections, availableHeight, ROW_GAP), LocalLinePictureWidth provides linePictureWidth) {
            LookaheadScope {
                SongSectionsLayout(
                    modifier = Modifier.semantics { isTraversalGroup = true },
                    minColumnWidth = MIN_COLUMN_WIDTH * fontScale,
                    narrowColumnWidth = NARROW_COLUMN_WIDTH * fontScale,
                    maxColumnWidth = MAX_COLUMN_WIDTH * fontScale,
                    columnGap = COLUMN_GAP,
                    sectionGap = leastSectionGapOf(isPaged = !isSingleColumn && sections.size <= MAX_CUT_SECTION_COUNT),
                    rowGap = ROW_GAP,
                    availableHeight = availableHeight,
                    maxRowHeight = availableHeight,
                    rowViewportHeight = rowViewportHeight,
                    rowViewportTopPadding = rowViewportTopPadding,
                    rowViewportBottomPadding = rowViewportBottomPadding,
                    stepButtonRoom = if (model.isCut) stepButtonRoom.copy(isKept = true) else stepButtonRoom,
                    screenLayoutDirection = screenLayoutDirection,
                    extraWidth = extraWidth,
                    units = units,
                    unitKeys = unitKeys,
                    cardKeys = cardKeys,
                    cardPadding = CARD_PADDING,
                    canCutSections = canCutSections,
                    isSingleColumn = isSingleColumn,
                    turnsByColumn = turnsByColumn,
                    viewportWidth = viewportWidth,
                    sectionGlides = sectionGlides,
                    glidesEveryMove = sectionMotion == SectionMotion.SPRING && !isResizing,
                    arrival = notationArrival,
                    sectionMeasurements = sectionMeasurements,
                    lyricsLineHeight = halfChordedLineHeight(textMeasurements, lyricsStyle),
                    centeringHold = centeringHold,
                    onRowsPlaced = rememberRowsWithSections(sections, notations.systemNotes, rememberTabDrawing(rememberRunStyles(lyricsStyle, chordStyle), textMeasurements, model.notation), onRowsPlaced),
                ) {
                    SongSectionChildren(
                        sections = sections,
                        units = units,
                        unitKeys = unitKeys,
                        cardKeys = cardKeys,
                        sectionGlides = sectionGlides,
                        sectionMotion = sectionMotion,
                        placesAtOnce = isResizing || isNotationArriving,
                        isTextScaling = isTextScaling,
                        model = model,
                        chordDiagrams = chordDiagrams,
                        chordLayouts = chordLayouts,
                        headerStyle = headerStyle,
                        lyricsStyle = lyricsStyle,
                        sentenceStyle = sentenceStyle,
                        chordStyle = chordStyle,
                        textMeasurements = textMeasurements,
                        notations = notations,
                        foldedRuns = foldedRuns,
                        headsUnnamedSections = headsUnnamedSections,
                        defaultLabels = defaultLabels,
                        fontScale = fontScale,
                    )
                }
            }
        }
        if (model.isCut) CutSongNotice(modifier = Modifier.align(Alignment.End).widthIn(max = if (turnsByColumn) viewportWidth else Dp.Infinity).padding(end = stepButtonRoom.atEnd).offset(y = -stepButtonRoom.atBottom))
    }
}

val MIN_COLUMN_WIDTH = 384.dp

/**
 * The narrowest a column that wraps lines may be, three quarters of [MIN_COLUMN_WIDTH]: taken only by a song whose lines mostly fit it,
 * and only where that saves a page or a single readable column would leave half of the width empty (see [fitsNarrowColumns]).
 */
internal val NARROW_COLUMN_WIDTH = 288.dp

internal val MAX_COLUMN_WIDTH = 560.dp

private val ROW_GAP = 16.dp

/**
 * The chunks of [sections]: every section that may be cut is composed as the chunks it may be cut into, which the layout
 * keeps together unless it cuts between two of them (see flowLikeAMagazine): its lines, and the Chords sections' slots,
 * one per row of diagrams. A folded section is one, since what is left of it is its header.
 */
@Composable
private fun rememberSongUnits(
    sections: List<RenderSection>,
    foldedSections: Set<String>,
    canCutSections: Boolean,
    notations: SongNotations,
): SongUnits {
    // An engraved tune plays its bars, two a line, rather than a line a staff system; one still drawn as text a line a row.
    val systemLines = notations.systemLines
    val areChordsInline = LocalChordsInline.current
    return remember(sections, foldedSections, canCutSections, systemLines, areChordsInline) {
        SongUnits.of(
            sections = sections,
            isFolded = { section -> section is RenderSection.Lines && section.foldKey in foldedSections },
            runSlotLines = { slot ->
                slot.tune?.let { systemLines[it] }
                    ?.let { notationSlotLines(it, slot.slot, isLastSlot = slot.slot == slot.slotCount - 1) } ?: 1
            },
            hiddenRows = { section -> hiddenRowsOf(section, foldedSections, areChordsInline) },
        ) { section ->
            when (section) {
                is RenderSection.Lines -> canCutSections && section.foldKey !in foldedSections
                // Folded, it is one item - its pill - whatever this says.
                is RenderSection.Chords -> canCutSections
                else -> false
            }
        }
    }
}

/** The measurements of the chunks of [units] of [sections], those whose content did not change taking their sizes from [sizesPool]. */
@Composable
private fun rememberSectionMeasurements(
    units: SongUnits,
    sections: List<RenderSection>,
    sizesPool: SectionSizesPool<UnitContent>,
    foldedSections: Set<String>,
    notations: SongNotations,
): SectionMeasurements {
    val sharedSections = remember { SharedSections() }
    return remember(units, sizesPool, foldedSections, notations) {
        SectionMeasurements(sizesPool.sizesFor(unitContentsOf(units, sections, sharedSections, foldedSections, notations)), flatPastWidestOf(units, sections))
    }
}

/** Half of what a chorded line takes with the reader's Chord distance in it: a line of lyrics alone where its chords stand among its words. */
@Composable
private fun halfChordedLineHeight(textMeasurements: SongTextMeasurements, lyricsStyle: TextStyle): Int {
    val distance = if (LocalChordsInline.current) 0f else LocalChordDistance.current
    return textMeasurements.lyricsLineHeight + with(LocalDensity.current) { (lyricsStyle.fontSize * distance).roundToPx() / 2 }
}
