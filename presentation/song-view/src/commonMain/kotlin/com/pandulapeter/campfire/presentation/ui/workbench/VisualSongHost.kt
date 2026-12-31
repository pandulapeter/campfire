/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricChords
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricWords
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockLines
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSuggestions
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockItems
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.SongSungLines
import com.pandulapeter.campfire.presentation.ui.backing.songGridBackingOf
import com.pandulapeter.campfire.presentation.ui.chart.LocalPartJumps
import com.pandulapeter.campfire.presentation.ui.chart.LocalVisualBackingFollow
import com.pandulapeter.campfire.presentation.ui.chart.PartJump
import com.pandulapeter.campfire.presentation.ui.chart.PartJumps
import com.pandulapeter.campfire.presentation.ui.chart.VisualBackingFollow
import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.LitSung
import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll
import com.pandulapeter.campfire.presentation.ui.chart.SongChartParts
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.chart.songChartPartsOf
import com.pandulapeter.campfire.presentation.ui.players.LocalWritingFor
import com.pandulapeter.campfire.presentation.ui.songLayout.rememberDefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songBacking.LocalSongStyleOpener
import com.pandulapeter.campfire.presentation.ui.songBacking.rememberTuneNotesHeard
import com.pandulapeter.campfire.presentation.ui.songView.BackingFollower
import com.pandulapeter.campfire.presentation.ui.songView.GridBacking
import com.pandulapeter.campfire.presentation.ui.songView.LocalBackingFollower
import com.pandulapeter.campfire.presentation.ui.songView.LocalGridBacking
import com.pandulapeter.campfire.presentation.ui.songView.LocalTabProblems
import com.pandulapeter.campfire.presentation.ui.songView.LocalTuneNotesHeard
import com.pandulapeter.campfire.presentation.ui.songView.TuneBeatHeard
import com.pandulapeter.campfire.presentation.ui.songView.rememberWhileEqual
import com.pandulapeter.campfire.presentation.ui.visual.LocalIsBarsOffered
import com.pandulapeter.campfire.presentation.ui.visual.LocalSongPress
import com.pandulapeter.campfire.presentation.ui.visual.LocalVisualPage
import com.pandulapeter.campfire.presentation.ui.visual.SongPress
import com.pandulapeter.campfire.presentation.ui.visual.LocalPickedChordPlace
import com.pandulapeter.campfire.presentation.ui.visual.VisualDrawnContents
import com.pandulapeter.campfire.presentation.ui.visual.lineAcrossOf
import com.pandulapeter.campfire.presentation.ui.visual.typedLinesOf
import com.pandulapeter.campfire.presentation.ui.visual.barsOfferedTo
import com.pandulapeter.campfire.presentation.ui.visual.rememberVisualDrawnContents
import com.pandulapeter.campfire.presentation.ui.visual.rememberLinesMovedFromOutside
import com.pandulapeter.campfire.presentation.ui.visual.withSourceEdited
import com.pandulapeter.campfire.presentation.ui.visual.LocalVisualPagePlace
import com.pandulapeter.campfire.presentation.ui.visual.VisualPagePlace
import com.pandulapeter.campfire.presentation.ui.visual.partOfSection
import androidx.compose.runtime.DisposableEffect
import com.pandulapeter.campfire.chordpro.edit.TabProblem
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.language.textDirection
import com.pandulapeter.campfire.presentation.ui.visual.VisualSong
import com.pandulapeter.campfire.presentation.ui.visual.VisualItemActions
import com.pandulapeter.campfire.presentation.ui.visual.VisualLineActions
import com.pandulapeter.campfire.presentation.ui.visual.VisualLineEditing
import com.pandulapeter.campfire.presentation.ui.visual.VisualAddActions
import com.pandulapeter.campfire.presentation.ui.visual.VisualSongActions
import com.pandulapeter.campfire.presentation.ui.visual.VisualTypedLineActions
import com.pandulapeter.campfire.presentation.ui.visual.LinePlace
import com.pandulapeter.campfire.presentation.ui.visual.PendingLine
import com.pandulapeter.campfire.presentation.ui.visual.blockOffsetOf
import com.pandulapeter.campfire.presentation.ui.visual.sectionAfterMove
import com.pandulapeter.campfire.presentation.ui.visual.shownBlocksOf
import kotlinx.coroutines.launch

/**
 * The song of the editor's Visual pane ([VisualSong]) and every sheet it opens: a grid's bar and section sheets, as the
 * chord lane's ([BarSheetHost], [SectionSheetHost], a section moving with the part holding it), a part's
 * ([VisualSectionSheetHost]), a note's ([VisualNoteSheetHost]), a change's ([VisualChangeSheetHost]), and a chord's ([LyricChordSheetHost]). Every edit is written
 * into the draft's text as it is when it runs ([edits], one undo step), a part found by its place among the song's
 * blocks (`ChordProSongBlocks`) and a chord by its line and bracket (`ChordProLyricChords`). The chord heard over a
 * sung syllable is lit, the part heard filled, and what was played dimmed as on song details, the page following the
 * backing once ([BackingFollower], over [visualGridBackingOf]); a part's name in another's head takes the page to it
 * ([PartJumps]: the workbench's where it provides them, so that the side panel's notes link to the song too). Without the
 * backing ([isBackingShown] false) only the song's own editing is offered, the parts' timings kept: no suggestions, Add
 * section, or styles, no sheet's backing controls, and no grid hidden from the song, a move passing one ([shownBlocksOf]).
 */
@Composable
internal fun VisualSongHost(
    modifier: Modifier,
    reading: BackingDraftReading,
    lane: ChordLane?,
    sectionDragScroll: SectionDragScroll,
    beat: () -> MetronomeBeat?,
    readLitBar: () -> Int?,
    readLitPass: () -> Int?,
    readLitSung: () -> LitSung?,
    keys: List<String>,
    notation: ChordNotation,
    styles: BackingStyles,
    session: BackingSession,
    edits: LaneEdits,
    removedFrom: ChordLane?,
    onRemovedFrom: (ChordLane?) -> Unit,
    isBackingShown: Boolean,
) {
    val labels = rememberDefaultSectionLabels()
    val parts = remember(reading, lane, labels) {
        songChartPartsOf(reading.blocks, lane, reading.lyricSections, reading.song, labels, reading.sungSuggestions, reading.gridNames, reading.tuneNames)
            .copy(blockTimings = reading.blockTimings)
    }
    val shownBlocks = remember(parts, lane, isBackingShown) { shownBlocksOf(parts.parts, lane, isBackingShown) }
    var openedBar by remember { mutableStateOf<Int?>(null) }
    var openedSection by remember { mutableStateOf<Int?>(null) }
    val draftMoves by session.moves.collectAsStateWithLifecycle()
    val sheets = rememberOpenedLyricSheets(draftMoves)
    val editing = remember { VisualLineEditing() }
    if (lane != null) GridSheetHosts(
        lane = lane,
        parts = parts,
        reading = reading,
        openedBar = openedBar,
        openedSection = openedSection,
        keys = keys,
        notation = notation,
        styles = styles,
        edits = edits,
        removedFrom = removedFrom,
        onRemovedFrom = onRemovedFrom,
        onBarOpened = { openedBar = it },
        onSectionOpened = { openedSection = it },
        isBackingShown = isBackingShown,
        shownBlocks = shownBlocks,
    )
    LyricSheetHosts(
        parts = parts,
        reading = reading,
        lane = lane,
        keys = keys,
        notation = notation,
        edits = edits,
        sheets = sheets,
        editing = editing,
        isBackingShown = isBackingShown,
        shownBlocks = shownBlocks,
        builtInOf = { id -> styles.builtIns.value?.firstOrNull { it.first == id }?.second },
    )
    val (gridBacking, tuneNotesHeard) = rememberGridBacking(reading, beat, session, rememberVisualSectionPlay(session).takeIf { isBackingShown }, styles)
    // The page follows the backing once, as song details' does, each line taking its light, fill, or dimming from it.
    val follower = remember(gridBacking) { gridBacking?.let(::BackingFollower) }
    if (follower != null) LaunchedEffect(follower) { follower.follow() }
    val linesMovedFromOutside = rememberLinesMovedFromOutside(reading.text, draftMoves = { session.moves.value }, typedLines = { editing.typedLines })
    val jumps = LocalPartJumps.current ?: remember(sectionDragScroll) { PartJumps(sectionDragScroll) }
    KeepPagePlace(jumps = jumps, parts = parts)
    ScrollBackAfterChordSheet(sheets = sheets, sectionDragScroll = sectionDragScroll)
    val drawnContents = rememberVisualDrawnContents(reading.text, parts.parts, reading.song.metadata.title, reading.song.textDirection == WritingDirection.RIGHT_TO_LEFT)
    val actions = rememberVisualSongActions(
        parts = parts,
        shownBlocks = shownBlocks,
        drawnContents = drawnContents,
        reading = reading,
        lane = lane,
        notation = notation,
        session = session,
        edits = edits,
        sheets = sheets,
        editing = editing,
        onBarOpened = { openedBar = it },
        onSectionOpened = { openedSection = it },
        jumps = jumps,
    )
    val currentBeat by rememberUpdatedState(beat)
    val readBeat = remember(session) { { currentBeat()?.takeIf { session.player.loop.value?.onlyTab == null } } }
    val pageFollow = rememberPageFollow(sectionDragScroll, editing, isFollowing = gridBacking != null)
    val press = remember { SongPress(isTyping = { editing.isTyping }) }
    CompositionLocalProvider(
        LocalGridBacking provides gridBacking,
        LocalTabProblems provides rememberTabProblems(reading, session.tabs.takeIf { isBackingShown }),
        LocalTuneNotesHeard provides tuneNotesHeard,
        LocalBackingFollower provides follower,
        LocalVisualBackingFollow provides pageFollow,
        LocalPartJumps provides jumps,
        LocalPickedChordPlace provides remember(sheets.chord, sheets.isChordRemoved) { sheets.pickedPlace() },
        LocalVisualPage provides sectionDragScroll,
        LocalSongPress provides press,
        LocalIsBarsOffered provides isBackingShown,
    ) {
        VisualSong(
            modifier = modifier.then(press.modifier).placeKeptAcrossWidths(jumps, sectionDragScroll, parts, isTyping = { editing.isTyping }).padding(bottom = rememberSheetRoom(sheets.chordSheetCovered)),
            song = reading.song,
            parts = parts,
            drawnContents = drawnContents,
            lane = lane,
            songStyle = reading.style?.name,
            sectionDragScroll = sectionDragScroll,
            readLitBar = readLitBar,
            readLitPass = readLitPass,
            readBeat = readBeat,
            readLitSung = readLitSung,
            notation = notation,
            isBackingShown = isBackingShown,
            shownBlocks = shownBlocks,
            linesMovedFromOutside = linesMovedFromOutside,
            actions = actions,
            editing = editing,
        )
    }
}

/**
 * What the song asks of its host, built once for the [edits], the [session], and the [sheets] so that a keystroke or a
 * beat recomposes no part or line for new callbacks alone: each reads the draft's parts, reading, and lane as they are
 * when it runs.
 */
@Composable
private fun rememberVisualSongActions(
    parts: SongChartParts,
    shownBlocks: List<Int>,
    drawnContents: VisualDrawnContents?,
    reading: BackingDraftReading,
    lane: ChordLane?,
    notation: ChordNotation,
    session: BackingSession,
    edits: LaneEdits,
    sheets: OpenedLyricSheets,
    editing: VisualLineEditing,
    onBarOpened: (Int) -> Unit,
    onSectionOpened: (Int) -> Unit,
    jumps: PartJumps,
): VisualSongActions {
    val currentParts by rememberUpdatedState(parts)
    val typedLines by rememberUpdatedState(remember(parts, shownBlocks) { typedLinesOf(shownBlocks.map(parts.parts::get)) })
    val currentDrawnContents by rememberUpdatedState(drawnContents)
    val currentReading by rememberUpdatedState(reading)
    val currentLane by rememberUpdatedState(lane)
    val currentNotation by rememberUpdatedState(notation)
    val currentOnBarOpened by rememberUpdatedState(onBarOpened)
    val currentOnSectionOpened by rememberUpdatedState(onSectionOpened)
    val scope = rememberCoroutineScope()
    val cropPasted = LocalPastedLyricsCrop.current
    val writingFor = LocalWritingFor.current
    return remember(edits, session, sheets, editing, jumps, cropPasted, writingFor) {
        VisualSongActions(
            onPartClicked = { block ->
                sheets.part = block
                val lyric = (currentParts.parts.getOrNull(block) as? SongPart.Lyrics)?.lyric
                // The style part edits the style of the section last opened.
                session.edit(lyric?.sungOver?.styleName?.takeUnless { it == currentReading.style?.name })
            },
            onPartDragged = edits::partDragged,
            onItemClicked = sheets::itemOpened,
            lines = VisualLineActions(
                onChordClicked = sheets::chordOpened,
                onChordMoved = edits::chordMoved,
                onMarkMoved = edits::markMoved,
                onChordRemoved = edits::chordRemoved,
                onWordsEdited = edits::wordsEdited,
                onLineJoined = edits::lineJoined,
                onLinesAdded = edits::linesAdded,
                onLineRemoved = edits::lineEmptied,
                typed = VisualTypedLineActions(
                    onChordOpened = sheets::chordOpenedWhileTyping,
                    onSectionSplit = { place, environment, label -> edits.sectionSplit(place.block, place.at, environment, label) },
                    onNoteAdded = { sheets.note = OpenedNote.New(it) },
                    onChangeAdded = { after, setting -> edits.changeAdded(after, setting, currentReading)?.let { sheets.change = it } },
                    onLineDeleted = edits::lineDeleted,
                    onLineDuplicated = edits::lineDuplicated,
                    onLineMoved = edits::lineMoved,
                    onLineFormatted = edits::lineFormatted,
                    lineAcross = { line, isUp -> lineAcrossOf(typedLines, line, isUp) },
                ),
                // The page model runs off the main thread, so the paste lands a moment later, in the part it was made in.
                onLyricsPasted = { place, text -> scope.launch { edits.lyricsPasted(place, cropPasted?.invoke(text) ?: text, currentNotation) } },
                items = VisualItemActions(
                    sourceOf = { currentDrawnContents?.sourceOf(it) },
                    onEdited = { line, previous, edit, run -> edits.changeTextMerged(run) { current -> withSourceEdited(current, line, previous, edit) } },
                    onMoved = edits::itemMoved,
                    canMove = { lines, isUp -> ChordProBlockItems.canItemMove(currentReading.text, lines, isUp) },
                    onRemoved = edits::itemRemoved,
                ),
            ),
            onBarClicked = { currentOnBarOpened(it) },
            onBarAdded = edits::barAdded,
            onSectionClicked = { index ->
                currentOnSectionOpened(index)
                session.edit(currentLane?.sections?.getOrNull(index)?.styleName?.takeUnless { it == currentReading.style?.name })
            },
            onSuggestionTaken = { environment ->
                println("Backing suggestion taken: ${currentParts.suggestions.firstOrNull { it.environment == environment }?.sections?.size} parts")
                edits.changeText { current -> ChordProSungSuggestions.withSuggestionTaken(current, environment) }
            },
            onBackingAdded = { block, section, label, bars ->
                if (bars != null) {
                    edits.barsTaken(section, bars)
                } else {
                    // A grid written for it lands above it: the part keeps its place on the screen as the grid comes in.
                    val top = jumps.topOf(PartJump.Lyrics(block))
                    val inserted = edits.backingAdded(section, label)
                    if (top != null && inserted != 0) scope.launch { jumps.holdStill(PartJump.Lyrics(block + inserted), top) }
                }
            },
            adding = VisualAddActions(
                onAdded = { after, addition ->
                    // What is added is selected at once: a tab or a tune is typed as written.
                    edits.partAdded(after, addition, selector = writingFor?.selector) { sheets.note = OpenedNote.AfterPart(it) }?.let { editing.startSource(it.first, it.count()) }
                },
                onChangeAddedBefore = { block, setting -> edits.changeAddedBefore(block, setting, currentReading)?.let { sheets.change = it } },
                onSectionAdded = { after, environment, label -> edits.sectionInserted(after, environment, label, writingFor?.selector, "Visual section added") },
                onChorusRepeated = edits::chorusRepeated,
            ),
            barsOfferedTo = { section -> barsOfferedTo(section, currentReading, currentLane, currentParts) },
        )
    }
}

/**
 * The page itself following what plays, as song details' does, but never under anything typed into; null while nothing
 * is followed ([isFollowing] false).
 */
@Composable
private fun rememberPageFollow(sectionDragScroll: SectionDragScroll, editing: VisualLineEditing, isFollowing: Boolean): VisualBackingFollow? {
    val follow = remember(sectionDragScroll, editing) { VisualBackingFollow(sectionDragScroll) { editing.isTyping } }.takeIf { isFollowing }
    if (follow != null) LaunchedEffect(follow) { follow.watchReader() }
    if (follow != null) LaunchedEffect(follow) { follow.watchHeard() }
    return follow
}

/** Keeps the editor's [VisualPagePlace] answering which part is at the page's top, by [jumps], while the song is shown. */
@Composable
private fun KeepPagePlace(jumps: PartJumps, parts: SongChartParts) {
    val place = LocalVisualPagePlace.current ?: return
    val currentParts by rememberUpdatedState(parts)
    DisposableEffect(place, jumps) {
        place.readTopBlock = {
            when (val target = jumps.partAtTop()) {
                is PartJump.Lyrics -> target.block
                is PartJump.Grid -> partOfSection(currentParts.parts, target.section)?.block
                null -> null
            }
        }
        onDispose { place.readTopBlock = null }
    }
}

/** A grid's bar and section sheets, as the chord lane's, a section moving with the part holding it. */
@Composable
private fun GridSheetHosts(
    lane: ChordLane,
    parts: SongChartParts,
    reading: BackingDraftReading,
    openedBar: Int?,
    openedSection: Int?,
    keys: List<String>,
    notation: ChordNotation,
    styles: BackingStyles,
    edits: LaneEdits,
    removedFrom: ChordLane?,
    onRemovedFrom: (ChordLane?) -> Unit,
    onBarOpened: (Int?) -> Unit,
    onSectionOpened: (Int?) -> Unit,
    isBackingShown: Boolean,
    shownBlocks: List<Int>,
) {
    BarSheetHost(
        lane = lane,
        opened = openedBar,
        removedFrom = removedFrom,
        blocksOf = { parts.parts.map { it.songBlock } },
        key = reading.key,
        keys = keys,
        notation = notation,
        change = edits::change,
        onRemoved = { onRemovedFrom(lane) },
        onDismiss = {
            onBarOpened(null)
            onRemovedFrom(null)
        },
    )
    SectionSheetHost(
        lane = lane,
        reading = reading,
        openedSection = openedSection,
        gridTitles = parts.gridTitles,
        styles = styles,
        change = edits::changeMerged,
        isSong = true,
        isBackingShown = isBackingShown,
        onMoved = { section, offset ->
            partOfSection(parts.parts, section)?.let { part ->
                blockOffsetOf(shownBlocks, part.block, offset)?.let { by ->
                    edits.changeText { current -> ChordProSongBlocks.withBlockMoved(current, part.block, by) }
                    // The sheet goes with the section it was opened on, to its new place among the lane's.
                    onSectionOpened(sectionAfterMove(parts.parts, section, by))
                }
            }
        },
        canMove = { section, offset -> partOfSection(parts.parts, section)?.let { blockOffsetOf(shownBlocks, it.block, offset) } != null },
        onDismiss = { onSectionOpened(null) },
    )
}

/**
 * The backing the lines are lit by and the parts' heads played from ([visualGridBackingOf]), reading the beat through
 * the latest [beat], which names the loop playing now: the first would light nothing for good where the pane was opened
 * while stopped. Its style chips open the song's styles ([LocalSongStyleOpener]), a built-in a
 * song names by its id named as [styles] name it. Its tabs are read for the [session]'s reader, its tunes are the
 * session's, and a tab
 * looping alone (`BackingLoop.onlyTab`) is lit alone, the lane's bars, which are the song's, not at all. With it, what
 * lights the notes heard in the tunes drawn ([LocalTuneNotesHeard]), which a drawn part reads beside the backing it is
 * drawn without.
 */
@Composable
private fun rememberGridBacking(
    reading: BackingDraftReading,
    beat: () -> MetronomeBeat?,
    session: BackingSession,
    play: VisualSectionPlay?,
    styles: BackingStyles,
): Pair<GridBacking?, ((tune: String) -> TuneBeatHeard?)?> {
    val currentBeat by rememberUpdatedState(beat)
    val tabs = session.tabs
    val tunes = session.tunes
    val opener = LocalSongStyleOpener.current
    val builtIns by styles.builtIns.collectAsStateWithLifecycle()
    val read = remember(reading, tabs, tunes, builtIns) { songGridBackingOf(reading.song, reading.text, builtIns, tabs, tunes) }
    // How its words are sung changes with most letters and is read as it is heard, so only the rest of it makes a new one.
    val sungLines by rememberUpdatedState(read?.sungLines ?: NOTHING_SUNG)
    val grids = rememberWhileEqual(read?.copy(sungLines = NOTHING_SUNG))
    val backing = remember(grids, play, opener, session) {
        grids?.let { visualGridBackingOf(it, sungLines = { sungLines }, beat = { currentBeat() }, play = play, opener = opener, tabAlone = { session.player.loop.value?.onlyTab }, loop = { session.player.loop.value }) }
    }
    return backing to rememberTuneNotesHeard(backing, grids?.tunes.orEmpty(), grids?.tuneTexts.orEmpty())
}

/** Why the tabs of [reading] are silent for [player] ([LocalTabProblems]), none without it (the backing not shown). */
@Composable
private fun rememberTabProblems(reading: BackingDraftReading, player: TabPlayer?): Map<Int, List<TabProblem>> =
    rememberWhileEqual(remember(reading, player) { if (player == null) emptyMap() else TabProblem.problemsIn(reading.song, player) })

private val NOTHING_SUNG = SongSungLines(emptyMap())

private fun LaneEdits.partDragged(block: Int, offset: Int) {
    println("Visual section dragged")
    changeText { current -> ChordProSongBlocks.withBlockMoved(current, block, offset) }
}

private fun LaneEdits.chordMoved(line: Int, bracket: Int, position: Int) {
    println("Visual chord moved")
    changeLine { current -> ChordProLyricChords.withChordMoved(ChordProLyricWords.withLineUnbroken(current, line), line, bracket, position) }
}

/**
 * The line at [place], every word and chord of it taken by typing, taken out of the text, one undo step with the typing
 * before it: where it stood, for typing to go on there, or null where its part does not stay. A paragraph's only line
 * takes the paragraph with it, and what stood before it (a note, a picture) then belongs to the part after it, so a part
 * counts as kept only where the text still holds as many.
 */
internal fun LaneEdits.lineEmptied(place: LinePlace, merge: Any?): PendingLine? {
    var pending: PendingLine? = null
    changeLineMerged(merge) { current ->
        val removed = ChordProBlockLines.withLineRemoved(current, place.block, place.at)
        val isPartKept = removed != null && ChordProSongBlocks.blocksOf(removed.text).size == ChordProSongBlocks.blocksOf(current).size
        pending = removed?.lines?.singleOrNull()?.takeIf { isPartKept }?.let { PendingLine(place.block, before = it) }
        removed?.text ?: current
    }
    println("Visual line removed: emptied")
    return pending
}

/** The line [line] joined to the one above it: the index of the line joined, null where it could not be. */
internal fun LaneEdits.lineJoined(line: Int): Int? {
    var joined: Int? = null
    changeLine { current -> ChordProLyricWords.lineJoined(ChordProLyricWords.withLineUnbroken(current, line), line).also { joined = it.lines.firstOrNull() }.text }
    println(if (joined == null) "Visual lines not joined" else "Visual lines joined")
    return joined
}

private fun LaneEdits.barAdded(section: Int) {
    println("Backing bar added")
    change { current -> withBarAdded(current, section) }
}
