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

import com.pandulapeter.campfire.presentation.ui.notation.AbcTune
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem

/**
 * Where an ABC tune is drawn: its run's first slot ([first]), and the slot drawing the staff system of each note it
 * writes, by the note's place in the tune's text ([notes], `NotationNoteBox.offset`), by which the page follows the
 * backing into the system heard ([SongRows.pieceOfTuneNotes]). No notes while the tune is drawn as its text.
 */
data class TunePlaces(val first: GridLinePlace, val notes: Map<Int, GridLinePlace>)

/**
 * The [TunePlaces] of each tune of [sections], by its text trimmed, as the backing names it; the notes of each staff
 * system as [systemNotes] has them (`SongNotations.systemNotes`). A run's slot draws its system of the same index, its
 * last every system from there on (`SongNotationBlock`), so a system past the slots is followed to the last. A tune
 * drawn twice (a chorus recalled) is named by its first place, the one its backing plays.
 */
internal fun tunePlacesOf(sections: List<RenderSection>, systemNotes: Map<AbcTune, List<Set<Int>>>): Map<String, TunePlaces> {
    val places = mutableMapOf<String, TunePlaces>()
    sections.forEachIndexed { section, rendered ->
        if (rendered !is RenderSection.Lines) return@forEachIndexed
        rendered.sectionItems.forEachIndexed { item, sectionItem ->
            val slot = sectionItem as? SectionItem.RunSlot
            val tune = slot?.tune
            if (tune == null || slot.slot != 0 || tune.text.trim() in places) return@forEachIndexed
            // Every slot of a run shares its tune's instance.
            val slotItems = mutableMapOf<Int, Int>()
            rendered.sectionItems.forEachIndexed { index, other -> if (other is SectionItem.RunSlot && other.tune === tune && other.slot !in slotItems) slotItems[other.slot] = index }
            val notes = mutableMapOf<Int, GridLinePlace>()
            systemNotes[tune].orEmpty().forEachIndexed { system, offsets ->
                val place = GridLinePlace(section, slotItems[minOf(system, slot.slotCount - 1)] ?: item)
                offsets.forEach { offset -> if (offset !in notes) notes[offset] = place }
            }
            places[tune.text.trim()] = TunePlaces(first = GridLinePlace(section, item), notes = notes)
        }
    }
    return places
}
