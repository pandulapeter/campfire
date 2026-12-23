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
import com.pandulapeter.campfire.presentation.ui.audience.AudienceView
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.SongDetailsSteps
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll.SongAutoScroller
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.SongDockState
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.SongStepper
import com.pandulapeter.campfire.presentation.ui.songView.SongPiece
import com.pandulapeter.campfire.presentation.ui.songView.SongRows
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.placeOf

/**
 * Reads the page the performer is on, for as long as the audience screen is shown. Everything it reads is snapshot state
 * the song details screen keeps for itself, so the performer's page neither waits for it nor is told of it.
 */
internal class AudiencePageReader(
    private val pagerState: PagerState,
) {
    private val places = AudiencePlaceTracker()

    /** The last page read, with the song it is of. */
    private var lastShown: Pair<String, List<SongPiece>>? = null

    /** Everything of the song that can be shown, for the rows it was made of: a song scrolling by itself is read on every frame. */
    private var wholeSong: Pair<SongRows, List<ShownItems>>? = null

    /** The page a self-scrolling song's audience is on ([scrolledAudiencePage]), with the song it is of. */
    private var held: Pair<String, List<SongPiece>>? = null

    /**
     * The page to show, or null while there is nothing to say yet and the one before stays: a finger is still moving the
     * song or turning to another, which may yet be let go of, or a song is still being read or laid out. A step is
     * followed as it starts, since it says at once where it ends. A song laid out anew, its window or its text of another
     * size, is not where its scroll says until it has been brought back to the place it was read at.
     *
     * What is heard says where the song is whatever moves on the performer's screen, so by any [view] but the page that is
     * told as the page turns after it, on the beat. A song scrolling by itself plays on into the next one of a setlist, whose
     * page starts it a moment after it is turned to: until it has, nothing is said of the next song either.
     */
    fun read(dock: SongDockState, steps: SongDetailsSteps, songs: List<Song>, view: AudienceView): AudienceSource? {
        if (pagerState.isScrollInProgress && !steps.pageStepper.isStepping) return null
        val page = pagerState.targetPage
        val song = songs.getOrNull(page) ?: return null
        val stepper = dock.steppers[page] ?: return null
        if (stepper.flingBehavior.isFollowingLayout) return null
        val rows = stepper.flingBehavior.rows
        val content = dock.contents[page]
        val heard = if (view == AudienceView.PAGE) null else playedPlace(song.fileName, dock, rows) ?: run {
            val scroller = steps.autoScrolling.takeIf { steps.isContinuous && it.isPlaying }?.scroller
            if (scroller?.playsSongOf(stepper) == false) return null
            scroller?.let { scrolledPlace(it, stepper, hasLeadIn = steps.autoScrolling.hasLeadIn) }
        }
        val shown = readShown(song.fileName, dock, page, stepper, steps) ?: lastShown?.takeIf { heard != null && it.first == song.fileName }?.second ?: return null
        lastShown = song.fileName to shown
        val shownItems = shown.toShownItems()
        val isPageRead = !steps.isContinuous || !stepper.isAtEnd || stepper.isAtStart
        return AudienceSource(
            title = song.title,
            artist = song.artist,
            inputs = content?.inputs,
            sections = rows.sections,
            shown = shownItems,
            isRightToLeft = content?.model?.textDirection == WritingDirection.RIGHT_TO_LEFT,
            isFirstPage = shown.isEmpty() || shown.first() == rows.pieces.firstOrNull(),
            view = view,
            song = if (view == AudienceView.PAGE) emptyList() else wholeSongOf(rows),
            place = if (view == AudienceView.PAGE) {
                null
            } else {
                places.placeIn(song.fileName, heard, AudiencePlaceTracker.Page(sections = rows.sections, shown = shownItems, layout = stepper.layout), isPageRead)
            },
        )
    }

    private fun wholeSongOf(rows: SongRows) = wholeSong?.takeIf { it.first === rows }?.second ?: rows.pieces.toShownItems().also { wholeSong = rows to it }

    /** Moves the audience to a section of the song the performer is on ([AudiencePlaceTracker.pick]). */
    fun pick(songs: List<Song>, sections: List<RenderSection>, section: Int) {
        songs.getOrNull(pagerState.targetPage)?.let { places.pick(it.fileName, sections, section) }
    }

    /** The line the song's backing is at. */
    private fun playedPlace(fileName: String, dock: SongDockState, rows: SongRows): SongPlace? =
        dock.backing?.heardLines?.get(fileName)?.invoke()?.let(rows::placeOf)?.let { SongPlace(section = it.section, item = it.item) }

    /** The line a song scrolling by itself has at its reading line, or the first of a section folded into one piece. */
    private fun scrolledPlace(scroller: SongAutoScroller, stepper: SongStepper, hasLeadIn: Boolean): SongPlace? {
        if (stepper.isAtEnd && !stepper.isAtStart) return null
        val position = scroller.playedPosition(hasLeadIn)
        return stepper.flingBehavior.rows.pieces.firstOrNull { it.end > position }?.let { SongPlace(section = it.section, item = it.items.first) }
    }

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
