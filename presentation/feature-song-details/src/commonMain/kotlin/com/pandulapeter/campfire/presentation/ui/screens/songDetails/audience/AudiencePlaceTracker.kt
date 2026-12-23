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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Where in the song the audience is, from the best there is to tell it by: what is heard, else the page the performer
 * stepped to, whose first section it then is. Nothing here guesses by the time that has passed.
 *
 * A section [picked][pick] on the preview holds until the performer's own place moves on: until another section is heard,
 * or another page is stepped to. What stops playing leaves the audience in the section it stopped in.
 */
internal class AudiencePlaceTracker {

    /** A class of its own for each pick, so that one section picked twice is two of them. */
    private class Pick(val song: String, val section: Int)

    /** State, so that whoever reads the place hears of a pick. The rest is only written as the place is read. */
    private var pick by mutableStateOf<Pick?>(null)
    private var taken: Pick? = null
    private var isPicked = false

    /** The section heard as the pick was made, which it holds against. */
    private var pickedOver: Int? = null

    /** Whether the song was played to the place. */
    private var isPlayedTo = false
    private var song: String? = null
    private var page: List<ShownItems>? = null
    private var place: SongPlace? = null

    fun pick(song: String, section: Int) {
        pick = Pick(song, section)
    }

    /**
     * The place in [song] with [heard] playing, null while nothing is, and [page] on the performer's screen.
     *
     * @param isPageRead Whether the page says where the song is. A song scrolled as far as it goes is played on to its last
     *   line with nothing moving, so its page as a whole is all there is to go by.
     */
    fun placeIn(song: String, heard: SongPlace?, page: List<ShownItems>, isPageRead: Boolean): SongPlace? {
        val last = place.takeIf { song == this.song }
        val asked = pick?.takeIf { it !== taken && it.song == song }
        // What played may stop before the performer's page has turned after it, which is then no step of theirs.
        val isFollowed = isPlayedTo && last != null && page.any { it.section == last.section }
        val isAnotherPage = last == null || page != this.page && !isFollowed
        val isHeld = isPicked && last != null && if (heard == null) !isAnotherPage else heard.section == pickedOver
        val next = when {
            asked != null -> {
                taken = asked
                pickedOver = heard?.section
                SongPlace(asked.section)
            }
            isHeld -> last
            heard != null -> heard
            !isPageRead -> null
            isAnotherPage -> page.firstOrNull()?.let { SongPlace(it.section) }
            else -> last.copy(item = null)
        }
        isPicked = asked != null || isHeld
        isPlayedTo = asked == null && (heard != null || isPlayedTo && next?.section == last?.section)
        this.song = song
        this.page = page
        place = next
        return next
    }
}
