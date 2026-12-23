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
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.SongDockState
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.SongStepper
import com.pandulapeter.campfire.presentation.ui.songView.SongPiece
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

    /** The page a self-scrolling song's audience is on ([scrolledAudiencePage]), with the song it is of. */
    private var held: Pair<String, List<SongPiece>>? = null

    /**
     * The page to show, or null while there is nothing to say yet and the one before stays: a finger is still moving the
     * song or turning to another, which may yet be let go of, or a song is still being read or laid out. A step is
     * followed as it starts, since it says at once where it ends. A song laid out anew, its window or its text of another
     * size, is not where its scroll says until it has been brought back to the place it was read at.
     *
     * What is heard says where the song is whatever moves on the performer's screen, so by any [view] but the page that is
     * told as the page turns after it, on the beat.
     */
    fun read(dock: SongDockState, steps: SongDetailsSteps, songs: List<Song>, view: AudienceView): AudienceSource? {
        if (pagerState.isScrollInProgress && !steps.pageStepper.isStepping) return null
        val page = pagerState.targetPage
        val song = songs.getOrNull(page) ?: return null
        val stepper = dock.steppers[page] ?: return null
        if (stepper.flingBehavior.isFollowingLayout) return null
        val rows = stepper.flingBehavior.rows
        val content = dock.contents[page]
        val heard = if (view == AudienceView.PAGE) null else heardPlace(song.fileName, dock, stepper, steps)
        val shown = readShown(song.fileName, dock, page, stepper, steps) ?: lastShown?.takeIf { heard != null && it.first == song.fileName }?.second ?: return null
        lastShown = song.fileName to shown
        val isPageRead = !steps.isContinuous || !stepper.isAtEnd || stepper.isAtStart
        return AudienceSource(
            title = song.title,
            artist = song.artist,
            inputs = content?.inputs,
            sections = rows.sections,
            shown = shown.toShownItems(),
            isRightToLeft = content?.model?.textDirection == WritingDirection.RIGHT_TO_LEFT,
            isFirstPage = shown.isEmpty() || shown.first() == rows.pieces.firstOrNull(),
            view = view,
            song = if (view == AudienceView.PAGE) emptyList() else rows.pieces.toShownItems(),
            place = if (view == AudienceView.PAGE) null else places.placeIn(song.fileName, heard, shown.toShownItems(), isPageRead),
        )
    }

    /** Moves the audience to the section of index [section] of the song the performer is on ([AudiencePlaceTracker.pick]). */
    fun pick(songs: List<Song>, section: Int) {
        songs.getOrNull(pagerState.targetPage)?.let { places.pick(it.fileName, section) }
    }

    /** What plays: the line the song's backing is at, or the one a song scrolling by itself has at its reading line. */
    private fun heardPlace(fileName: String, dock: SongDockState, stepper: SongStepper, steps: SongDetailsSteps): SongPlace? {
        val rows = stepper.flingBehavior.rows
        dock.backing?.heardLines?.get(fileName)?.invoke()?.let { line ->
            rows.placeOf(line)?.let { return SongPlace(section = it.section, item = it.item) }
        }
        if (!steps.isContinuous || !steps.autoScrolling.isPlaying || stepper.isAtEnd && !stepper.isAtStart) return null
        val position = steps.autoScrolling.scroller?.playedPosition ?: return null
        val piece = rows.pieces.firstOrNull { it.end > position } ?: return null
        return SongPlace(section = piece.section, item = piece.items.first.takeIf { it == piece.items.last })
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
