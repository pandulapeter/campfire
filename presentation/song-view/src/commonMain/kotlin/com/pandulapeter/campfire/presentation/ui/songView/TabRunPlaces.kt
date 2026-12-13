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

import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabWrapper
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind
import com.pandulapeter.campfire.presentation.ui.songLayout.monospaceText
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem

/** A tab's system as the backing names it ([TabHeard]): its tab environment, and its index among the tab's systems. */
data class TabSystemKey(val environment: Int, val system: Int)

/**
 * Where a page's tabs are drawn, worked out once per sections ([tabRunPlacesOf]): the index of the first system of each
 * run of tab lines among its tab's systems ([firstSystems], by the run's lines), by which a run finds the bar heard among
 * its own, and where each system is drawn ([systems]), by which the page follows the backing into it.
 */
internal class TabRunPlaces(val firstSystems: Map<List<ChordProLine>, Int>, val systems: Map<TabSystemKey, GridLinePlace>)

/**
 * The [TabRunPlaces] of [sections]. A tab's systems are counted over its runs in the order drawn, a run drawn twice (a
 * chorus recalled) by its first place, as the backing hears a tab once. A system is placed at the run's slot of its own
 * index where the run has as many: a run that fits the page draws a system a slot; one cut into more rows is followed to
 * no later than its system's own row.
 */
internal fun tabRunPlacesOf(sections: List<RenderSection>): TabRunPlaces {
    val firstSystems = mutableMapOf<List<ChordProLine>, Int>()
    val systems = mutableMapOf<TabSystemKey, GridLinePlace>()
    val counts = mutableMapOf<Int, Int>()
    sections.forEachIndexed { section, rendered ->
        if (rendered !is RenderSection.Lines) return@forEachIndexed
        rendered.sectionItems.forEachIndexed { item, sectionItem ->
            val slot = sectionItem as? SectionItem.RunSlot
            if (slot == null || slot.kind != FoldableKind.TAB || slot.slot != 0 || slot.run in firstSystems) return@forEachIndexed
            val environment = (slot.run.first() as? ChordProLine.Tab)?.environment ?: return@forEachIndexed
            val lines = slot.run.map { it.monospaceText.orEmpty() }
            val count = ChordProTabWrapper.systemRanges(lines).count { range -> ChordProTabWrapper.isTablature(lines.slice(range)) }
            val first = counts[environment] ?: 0
            firstSystems[slot.run] = first
            repeat(count) { system ->
                val drawnIn = rendered.sectionItems.indexOfFirst { (it as? SectionItem.RunSlot)?.let { other -> other.run == slot.run && other.slot == system } == true }
                val key = TabSystemKey(environment, first + system)
                if (key !in systems) systems[key] = GridLinePlace(section, if (drawnIn >= 0) drawnIn else item)
            }
            counts[environment] = first + count
        }
    }
    return TabRunPlaces(firstSystems, systems)
}
