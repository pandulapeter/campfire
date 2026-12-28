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

import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.GridToken
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabChords
import com.pandulapeter.campfire.presentation.ui.notation.NotationChordSpelling
import com.pandulapeter.campfire.presentation.ui.notation.abcChordRowsOf
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem

/**
 * The chords of a song's tabs and sheet music as rows of a grid, named as [spelling] names the page's, each page of
 * [source] having those of what the performer's page draws of the run there.
 *
 * A page that starts within a tab does not name the chord sounding there: the first chord on it is the first one written
 * over its own systems ([ChordProTabChords.rowsOf]).
 */
internal class AudienceRunChords(
    private val spelling: NotationChordSpelling,
    private val source: AudienceSource,
) {
    /**
     * The rows of the run of [run] whose [shownSlots] are on the page, none for a grid or a run with no chords written. A
     * run drawn on more than one page has on each the bars of its staves, or the systems of its tab, there. A system wider
     * than the screen, cut wherever it fits, is whole on every page that holds some of it, and so is a tune drawn as text.
     */
    fun rowsOf(run: SectionItem.RunSlot, shownSlots: Set<Int>): List<List<GridToken>> = when (run.kind) {
        FoldableKind.TAB -> ChordProTabChords.rowsOf(run.run.map { (it as? ChordProLine.Tab)?.text.orEmpty() }, spelling.notation, shownLinesOf(run, shownSlots))
        FoldableKind.VERBATIM -> run.tune?.let { tune -> abcChordRowsOf(tune, spelling, shownNotesOf(tune.text, run.slotCount, shownSlots)) }.orEmpty()
        FoldableKind.GRID -> emptyList()
    }

    /** The lines of the tab [run] on the page, null for all of them. */
    private fun shownLinesOf(run: SectionItem.RunSlot, shownSlots: Set<Int>): Set<Int>? = if (shownSlots.size == run.slotCount) {
        null
    } else {
        source.tabLines[run.runFoldKey]?.let { lines -> shownSlots.flatMapTo(mutableSetOf()) { lines.getOrNull(it).orEmpty() } }
    }

    private fun shownNotesOf(tune: String, slotCount: Int, shownSlots: Set<Int>): Map<Int, Boolean> {
        if (shownSlots.size == slotCount) return emptyMap()
        return source.tunes[tune.trim()]?.notes.orEmpty().mapValues { (_, place) ->
            val slot = (source.sections.getOrNull(place.section) as? RenderSection.Lines)?.sectionItems?.getOrNull(place.item) as? SectionItem.RunSlot
            slot?.slot in shownSlots
        }
    }
}
