/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience

import androidx.compose.foundation.pager.PagerState
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.SongDetailsSteps
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.SongDockState
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.SongStepper
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.isBetweenSongs
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind
import com.pandulapeter.campfire.presentation.ui.songView.GridLinePlace
import com.pandulapeter.campfire.presentation.ui.songView.SongPiece
import com.pandulapeter.campfire.presentation.ui.songView.SongRows
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem
import com.pandulapeter.campfire.presentation.ui.songView.placeOf

/**
 * Reads the page the performer is on, for as long as the audience screen is shown. Everything it reads is snapshot state
 * the song details screen keeps for itself, so the performer's page neither waits for it nor is told of it.
 */
internal class AudiencePageReader(
    private val pagerState: PagerState,
) {
    /** The last page read, with the song it is of. */
    private var lastShown: Pair<String, List<SongPiece>>? = null

    /** The page a self-scrolling song's audience is on ([scrolledAudiencePage]), with the song it is of. */
    private var held: Pair<String, List<SongPiece>>? = null

    /**
     * The page to show, or null while there is nothing to say yet and the one before stays: a finger is still moving the
     * song or turning to another, which may yet be let go of, or a song is still being read or laid out. A step, and a
     * fling within a song, is followed as it starts, since it says at once where it ends. A song laid out anew, its window
     * or its text of another size, is not where its scroll says until it has been brought back to the place it was read at.
     *
     * The section played is told of whatever a finger does to the performer's page, over the page before while it does.
     *
     * @param isPlayedSectionRead Whether the section a backing plays is to stand out, without which the beats are not read.
     * @param areChordsRead Whether the chords are shown, without which nothing is asked of where the lines of a tab are.
     */
    fun read(dock: SongDockState, steps: SongDetailsSteps, songs: List<Song>, isPlayedSectionRead: Boolean, areChordsRead: Boolean): AudienceSource? {
        if (pagerState.isBetweenSongs && !steps.pageStepper.isStepping) return null
        val page = pagerState.targetPage
        val song = songs.getOrNull(page) ?: return null
        val stepper = dock.steppers[page] ?: return null
        if (stepper.flingBehavior.isFollowingLayout) return null
        val rows = stepper.flingBehavior.rows
        val content = dock.contents[page]
        val playedSection = if (isPlayedSectionRead) playedSectionOf(song.fileName, dock, rows) else null
        val shown = readShown(song.fileName, dock, page, stepper, steps)
            ?: lastShown?.takeIf { playedSection != null && it.first == song.fileName }?.second
            ?: return null
        lastShown = song.fileName to shown
        val shownItems = shown.toShownItems(rows.pieces)
        return AudienceSource(
            title = song.title,
            artist = song.artist,
            inputs = content?.inputs,
            sections = rows.sections,
            shown = shownItems,
            isRightToLeft = content?.model?.textDirection == WritingDirection.RIGHT_TO_LEFT,
            isFirstPage = shown.isEmpty() || shown.first() == rows.pieces.firstOrNull(),
            playedSection = playedSection,
            tunes = rows.tunes,
            tabLines = if (areChordsRead) rows.tabLinesOf(shownItems) else emptyMap(),
        )
    }

    /** The section holding the line the song's backing plays, or is paused at. */
    private fun playedSectionOf(fileName: String, dock: SongDockState, rows: SongRows): Int? =
        dock.backing?.heardLines?.get(fileName)?.invoke()?.let(rows::placeOf)?.section

    private fun readShown(fileName: String, dock: SongDockState, page: Int, stepper: SongStepper, steps: SongDetailsSteps): List<SongPiece>? {
        val rows = stepper.flingBehavior.rows
        return when {
            // Nothing of the song is on the page: it is empty, has only chords and is read without them, or cannot be read.
            stepper.flingBehavior.isLaidOut && rows.pieces.isEmpty() -> emptyList()
            dock.contents[page] == null -> null
            steps.isContinuous -> readScrolled(fileName, stepper, steps)
            stepper.headedOffset == null -> null
            else -> stepper.shownPieces?.takeIf { it.isNotEmpty() }
        }
    }

    private fun readScrolled(fileName: String, stepper: SongStepper, steps: SongDetailsSteps): List<SongPiece>? {
        // Moved by itself, a song says where it is on every frame; moved by hand, once it is let go of.
        if (stepper.headedOffset == null && !steps.autoScrolling.isPlaying) return null
        val page = scrolledAudiencePage(
            held = held?.takeIf { it.first == fileName }?.second,
            pieces = stepper.flingBehavior.rows.pieces,
            shown = stepper.shownPieces ?: return null,
            readingLine = stepper.readingLine,
            isAtStart = stepper.isAtStart,
            isAtEnd = stepper.isAtEnd,
        )
        held = fileName to page
        return page.takeIf { it.isNotEmpty() }
    }
}

/** The lines each slot of the tabs' runs that [shown] holds only a part of draws, by the run's key: a run all there needs none. */
internal fun SongRows.tabLinesOf(shown: List<ShownItems>): Map<String, List<Set<Int>>> = shown.flatMap { (section, items) ->
    val sectionItems = (sections.getOrNull(section) as? RenderSection.Lines)?.sectionItems.orEmpty()
    listOf(items.first, items.last).mapNotNull { item ->
        val run = (sectionItems.getOrNull(item) as? SectionItem.RunSlot)?.takeIf { it.kind == FoldableKind.TAB } ?: return@mapNotNull null
        val first = item - run.slot
        if (first in items && first + run.slotCount - 1 in items) null else run.runFoldKey to tabLinesAt(GridLinePlace(section, first))
    }
}.toMap()
