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
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection

/**
 * Where in the song the audience is, from the best there is to tell it by: what is heard, else the page the performer
 * stepped to, whose first section it then is. Nothing here guesses by the time that has passed.
 *
 * A section [picked][pick] on the preview holds until the performer's own place moves on: until another section is heard,
 * or another page is stepped to. What stops playing leaves the audience in the section it stopped in. A song laid out anew
 * (its window or its text of another size, a section folded, its chords switched on) is no step, whatever page it makes of
 * the place, and has the same place under another index where sections came or went.
 */
internal class AudiencePlaceTracker {

    /** A class of its own for each pick, so that one section picked twice is two of them. */
    private class Pick(val song: String, val sections: List<RenderSection>, val section: Int)

    /** State, so that whoever reads the place hears of a pick. The rest is only written as the place is read. */
    private var pick by mutableStateOf<Pick?>(null)
    private var taken: Pick? = null
    private var isPicked = false

    /** The section heard as the pick was made, which it holds against. */
    private var pickedOver: Int? = null

    /** Whether the song was played to the place. */
    private var isPlayedTo = false
    private var song: String? = null
    private var page: Page? = null
    private var place: SongPlace? = null

    /**
     * What the performer has on their screen.
     *
     * @param sections The song's, which every index of a section counts.
     * @param layout Equal for as long as another page shown can only be the performer's own step.
     */
    data class Page(val sections: List<RenderSection>, val shown: List<ShownItems>, val layout: Any)

    /** Moves the audience to the section of index [section] among [sections], the song's as the performer picked it. */
    fun pick(song: String, sections: List<RenderSection>, section: Int) {
        pick = Pick(song, sections, section)
    }

    /**
     * The place in [song] with [heard] playing, null while nothing is, and [page] on the performer's screen.
     *
     * @param isPageRead Whether the page says where the song is. A song scrolled as far as it goes is played on to its last
     *   line with nothing moving, so its page as a whole is all there is to go by.
     */
    fun placeIn(song: String, heard: SongPlace?, page: Page, isPageRead: Boolean): SongPlace? {
        val lastPage = this.page?.takeIf { song == this.song }
        val last = if (lastPage == null) null else place?.movedTo(page.sections, from = lastPage.sections)
        if (lastPage != null) pickedOver = pickedOver?.let { lastPage.sections.sectionIn(page.sections, it) }
        val asked = pick?.takeIf { it !== taken && it.song == song }
        val askedSection = asked?.let { it.sections.sectionIn(page.sections, it.section) }
        val isStepped = last == null || isStep(from = lastPage, to = page, last = last)
        val isHeld = isPicked && last != null && if (heard == null) !isStepped else heard.section == pickedOver
        val next = when {
            askedSection != null -> SongPlace(askedSection)
            isHeld -> last
            heard != null -> heard
            !isPageRead -> null
            isStepped -> page.shown.firstOrNull()?.let { SongPlace(it.section) }
            else -> last.copy(item = null)
        }
        if (asked != null) {
            taken = asked
            pickedOver = heard?.section
        }
        isPicked = askedSection != null || isHeld
        isPlayedTo = askedSection == null && (heard != null || isPlayedTo && next?.section == last?.section)
        this.song = song
        this.page = page
        place = next
        return next
    }

    /** Whether the page [to] is one the performer stepped to, rather than [from] laid out anew with [last] in it. */
    private fun isStep(from: Page?, to: Page, last: SongPlace): Boolean {
        val isLaidOutAnew = from?.layout != to.layout
        return when {
            from?.shown == to.shown && !isLaidOutAnew -> false
            // What played may stop before the performer's page has turned after it, which is then no step of theirs.
            (isPlayedTo || isLaidOutAnew) && to.shown.any { it.section == last.section } -> false
            // A part picked need never have been on the performer's page.
            else -> !(isLaidOutAnew && isPicked)
        }
    }

    private fun SongPlace.movedTo(sections: List<RenderSection>, from: List<RenderSection>) =
        if (sections === from) this else from.sectionIn(sections, section)?.let { SongPlace(it) }
}
