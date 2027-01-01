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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.PartJump
import com.pandulapeter.campfire.presentation.ui.chart.SongChartParts
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.players.LocalWritingFor
import com.pandulapeter.campfire.presentation.ui.visual.LyricSectionActions
import com.pandulapeter.campfire.presentation.ui.visual.pictureLineAfter
import com.pandulapeter.campfire.presentation.ui.visual.PendingLine
import com.pandulapeter.campfire.presentation.ui.visual.VisualLineEditing
import com.pandulapeter.campfire.presentation.ui.visual.VisualSectionNames
import com.pandulapeter.campfire.presentation.ui.visual.VisualPartPlayers
import com.pandulapeter.campfire.presentation.ui.visual.VisualSectionSheet
import com.pandulapeter.campfire.presentation.ui.visual.blockOffsetOf
import com.pandulapeter.campfire.presentation.ui.visual.visualPartTitleOf

/**
 * The sheet of the part at [opened] of the Visual pane's song ([VisualSectionSheet]), a part that is no grid: every edit
 * written through `ChordProSongBlocks` into the draft's text as it is when it runs ([edits]), the part found again by
 * its place. A recall and a block handed to another program offer Duplicate, Move up, Move down, and Remove alone. What
 * an action wrote, and a part moved, flash on the page once the sheet has slid out ([SheetAftermath]). A
 * lyric section's own actions ([LyricSectionActions]) close the sheet once done; a section added below, or a tab or a
 * tune added after it, is typed into once the sheet has slid out ([editing]), so the field's focus is not the closing
 * sheet's. The sheet follows a moved part, and one given bars of its own, which then stands a place further on
 * ([onOpened]); what plays under it only with the backing ([isBackingShown]). It moves among the parts drawn
 * ([shownBlocks]), passing any that are not. Once Remove or Merge with the one above is pressed it shows the part as it was until it has slid out, every control
 * inert: its place is then the next part's.
 */
@Composable
internal fun VisualSectionSheetHost(
    parts: SongChartParts,
    opened: Int?,
    lane: ChordLane?,
    reading: BackingDraftReading,
    edits: LaneEdits,
    onOpened: (Int?) -> Unit,
    editing: VisualLineEditing,
    onNoteAdded: (after: Int?) -> Unit,
    isBackingShown: Boolean,
    shownBlocks: List<Int>,
) {
    // The part gone and the parts it was among, so that its title, a place's name, is the one it had.
    var gone by remember { mutableStateOf<Pair<SongChartParts, SongPart.Lyrics>?>(null) }
    val aftermath = rememberSheetAftermath()
    val currentParts by rememberUpdatedState(parts)
    val shownAfterClose = { written: Int -> aftermath.flash { jumpTargetOf(currentParts, written) } }
    val shownParts = gone?.first ?: parts
    val part = gone?.second ?: opened?.let(parts.parts::getOrNull) as? SongPart.Lyrics ?: return
    val isGone = gone != null
    val block = part.songBlock
    val edit = { kind: String, action: (String) -> String ->
        if (!isGone) {
            println("Visual section $kind")
            edits.changeText(action)
        }
    }
    val lyric = part.lyric?.takeUnless { it.isRecall }
    // A recall, and a block handed to another program, are only moved, copied, and removed here; Text edits them.
    val isOwnLyrics = block.isLyricSection && block.recall == null
    VisualSectionSheet(
        title = visualPartTitleOf(shownParts, part),
        canMoveUp = blockOffsetOf(shownBlocks, part.block, -1) != null,
        canMoveDown = blockOffsetOf(shownBlocks, part.block, 1) != null,
        canRemove = isGone || parts.parts.size > 1,
        onDuplicate = {
            edit("duplicated") { ChordProSongBlocks.withBlockDuplicated(it, part.block) }
            if (!isGone) shownAfterClose(part.block + 1)
        },
        onMadeRepeat = if (isOwnLyrics && !isGone && remember(reading.text, part.block) { ChordProBlockSections.withChorusRepeated(reading.text, part.block) != null }) {
            {
                edit("made a repeat") { ChordProBlockSections.withChorusRepeated(it, part.block)?.text ?: it }
                gone = parts to part
                shownAfterClose(part.block)
            }
        } else {
            null
        },
        onRepeat = if (isOwnLyrics && block.type == SectionType.Chorus && isChorusRecalledAfter(shownParts, part)) {
            {
                if (!isGone) {
                    edits.chorusRepeated(part.block)?.let(shownAfterClose)
                }
            }
        } else {
            null
        },
        onMoved = { offset ->
            blockOffsetOf(shownBlocks, part.block, offset)?.let { by ->
                edit("moved") { ChordProSongBlocks.withBlockMoved(it, part.block, by) }
                if (!isGone) onOpened(part.block + by).also { aftermath.moved() }
            }
        },
        onRemove = {
            edit("removed") { ChordProSongBlocks.withBlockRemoved(it, part.block) }
            gone = parts to part
        },
        onDismiss = {
            gone = null
            onOpened(null)
            aftermath.closed(standingOn = jumpTargetOf(currentParts, part.block).takeUnless { isGone })
        },
        names = if (isOwnLyrics) partNamesOf(block, rename = { environment, label -> edit("renamed") { ChordProSongBlocks.withBlockRenamed(it, part.block, environment, label) } }) { environment, label ->
            // A run of typing into the name is one undo step, as a typed line is.
            if (!isGone) edits.changeTextMerged(PartNameEdit(part.block)) { ChordProSongBlocks.withBlockRenamed(it, part.block, environment, label) }
        } else null,
        players = playersOf(reading.text, block, isOwnLyrics && !isGone) { selector ->
            edit("players set: ${selector ?: "any instrument"}") { ChordProConditionals.withSelectorOnLine(it, block.startLine, selector) }
        },
        lyricActions = if (isGone || !isOwnLyrics) {
            null
        } else {
            @Composable { close ->
                OwnLyricActions(
                    parts = parts,
                    part = part,
                    reading = reading,
                    edits = edits,
                    editing = editing,
                    isBackingShown = isBackingShown,
                    onNoteAdded = onNoteAdded,
                    onTypedAfterClose = { written, start -> aftermath.typeInto(target = { jumpTargetOf(currentParts, written) }, start = start) },
                    onShownAfterClose = shownAfterClose,
                    onMerged = { gone = parts to part },
                    close = close,
                )
            }
        },
        timing = if (isOwnLyrics) { { PartTimingControls(reading = reading, block = part.block, edits = edits, isEnabled = !isGone) } } else null,
        backing = if (isOwnLyrics && lyric != null && isBackingShown) {
            {
                SungSectionBacking(
                    // A song with no grid yet plays its parts over nothing, which Add backing changes.
                    lane = lane ?: remember { ChordLane(sections = emptyList(), heard = emptyList()) },
                    reading = reading,
                    songParts = shownParts,
                    lyric = lyric,
                    changeText = { action -> if (!isGone) edits.changeText(action) },
                    addBacking = { section, label -> if (isGone) 0 else edits.backingAdded(section, label) },
                    addNewBars = { section, label -> if (isGone) 0 else edits.newBarsAdded(section, label) },
                    onMoved = { by -> onOpened(part.block + by) },
                )
            }
        } else {
            null
        },
    )
}

/**
 * What a lyric section of the song's own can have done to it and around it ([LyricSectionActions]), each closing the sheet
 * ([close]): what is added typed into once it has slid out ([onTypedAfterClose], its place), anything else it wrote or changed shown
 * then ([onShownAfterClose], its place), the part merged away gone at once ([onMerged]).
 */
@Composable
private fun OwnLyricActions(
    parts: SongChartParts,
    part: SongPart.Lyrics,
    reading: BackingDraftReading,
    edits: LaneEdits,
    editing: VisualLineEditing,
    isBackingShown: Boolean,
    onNoteAdded: (after: Int?) -> Unit,
    onTypedAfterClose: (block: Int, start: () -> Unit) -> Unit,
    onShownAfterClose: (block: Int) -> Unit,
    onMerged: () -> Unit,
    close: () -> Unit,
) {
    val writingFor = LocalWritingFor.current
    LyricSectionActions(
        onSectionAdded = { environment, label ->
            edits.sectionInserted(part.block, environment, label, writingFor?.selector, "Visual section inserted")?.let { onTypedAfterClose(it) { editing.startPending(PendingLine(it, before = null)) } }
            close()
        },
        onChorusRepeated = if (isChorusRecalledAfter(parts, part)) {
            {
                edits.chorusRepeated(part.block)?.let(onShownAfterClose)
                close()
            }
        } else {
            null
        },
        metadata = reading.song.metadata,
        pictureAfter = { pictureLineAfter(part.songBlock) },
        isBarsOffered = isBackingShown,
        onAdded = { addition ->
            edits.partAdded(part.block, addition, selector = writingFor?.selector, onNote = onNoteAdded)?.let { (block, typedLines) ->
                if (typedLines == null) onShownAfterClose(block) else onTypedAfterClose(block) { editing.startSource(typedLines.first, typedLines.count()) }
            }
            close()
        },
        onMerged = if (remember(reading.text, part.block) { ChordProBlockSections.withBlockMerged(reading.text, part.block) != null }) {
            {
                edits.sectionMerged(part.block)
                onMerged()
                onShownAfterClose(part.block - 1)
                close()
            }
        } else {
            null
        },
        chordSources = remember(parts, part) { chordSourcesOf(parts, part) }.map { it.block to visualPartTitleOf(parts, it) },
        onChordsCopied = { source ->
            edits.chordsCopied(source, part.block)
            onShownAfterClose(part.block)
            close()
        },
    )
}

/** Where the page shows the part at [block] of [parts]: a block holding grids is drawn as the lane's sections. */
internal fun jumpTargetOf(parts: SongChartParts, block: Int): PartJump =
    (parts.parts.getOrNull(block) as? SongPart.Grids)?.sections?.firstOrNull()?.let(PartJump::Grid) ?: PartJump.Lyrics(block)

/**
 * Who [block] is for on its sheet ([VisualPartPlayers]), where it [isOffered] and its own start line can take a selector
 * (`{start_of_verse}`, never `{start_of_solo}`); null for a part with no start line of its own (a paragraph, a heading).
 */
private fun playersOf(text: String, block: SongBlock, isOffered: Boolean, onPicked: (String?) -> Unit): (@Composable () -> Unit)? {
    if (!isOffered || block.environment == null) return null
    return {
        val line = remember(text, block.startLine) { text.lines().getOrNull(block.startLine)?.takeIf(ChordProConditionals::canTakeSelector) }
        if (line != null) VisualPartPlayers(written = ChordProConditionals.selectorOn(line), onPicked = onPicked)
    }
}

/**
 * The parts whose chords [part] can take (Use chords of…): every other lyric section holding a chord, those of [part]'s
 * own kind first, none where [part] has no line to take them.
 */
private fun chordSourcesOf(parts: SongChartParts, part: SongPart.Lyrics): List<SongPart> {
    if (part.songBlock.lines.none { it.lyrics != null } || !part.songBlock.isLyricSection) return emptyList()
    return parts.parts.filter { other ->
        other.block != part.block && other.songBlock.isLyricSection && other.songBlock.recall == null &&
            other.songBlock.lines.any { line -> line.lyrics?.chords?.any { !it.isAnnotation } == true }
    }.sortedBy { if (it.songBlock.type == part.songBlock.type) 0 else 1 }
}

/** The name of [block] on its sheet ([VisualSectionNames]): a kind picked handed to [rename], a name typed to [type]. */
private fun partNamesOf(
    block: SongBlock,
    rename: (environment: String, label: String?) -> Unit,
    type: (environment: String, label: String?) -> Unit,
): @Composable () -> Unit = { VisualSectionNames(block = block, onRenamed = rename, onTyped = type) }

/** What merges the names typed into one part's field into one undo step. */
private data class PartNameEdit(val block: Int)

/**
 * Whether a `{chorus}` after [part] repeats everybody's chorus ([ChordProSongBlocks.chorusRecallsAfter]), read in the
 * [parts] it is among: a part gone stands past the end of those left while its sheet slides out.
 */
@Composable
private fun isChorusRecalledAfter(parts: SongChartParts, part: SongPart) =
    remember(parts) { ChordProSongBlocks.chorusRecallsAfter(parts.parts.map { it.songBlock }) }.getOrElse(part.block) { false }
