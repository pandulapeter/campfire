/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy

/** A place among the sections laid out to be dragged, holding the [section] that stands there now. */
@Stable
internal class SectionPlace<T>(section: T) {

    var section by mutableStateOf(section, structuralEqualityPolicy())
}

/**
 * The sections of [ReorderableSections] as laid out, a place for each, holding what stands there now, so that a change of
 * what a section holds lays nothing out anew. Where a drag left them is the layout's own, which holds until the sections
 * have changed as it asked: [isDragged] tells that it did.
 */
@Stable
internal class SectionArrangement<T>(sections: List<T>) {

    val places = sections.map { SectionPlace(it) }

    var isDragged = false

    val sections get() = places.map { it.section }
}

/** The [SectionArrangement] of each list of sections handed to it ([of]), in turn. */
internal class SectionArrangements<T> {

    private var arrangement = SectionArrangement<T>(emptyList())

    /** The arrangement [sections] stand in: the one before, unless there are more or fewer of them, or it was dragged and they changed. */
    fun of(sections: List<T>): SectionArrangement<T> {
        if (sections.size != arrangement.places.size || arrangement.isDragged && sections != arrangement.sections) {
            arrangement = SectionArrangement(sections)
        } else {
            // Written as `rememberUpdatedState` writes: before any place reads it, so each is composed with its own.
            arrangement.places.forEachIndexed { index, place -> place.section = sections[index] }
        }
        return arrangement
    }
}

@Composable
internal fun <T> rememberSectionArrangement(sections: List<T>): SectionArrangement<T> {
    val arrangements = remember { SectionArrangements<T>() }
    return remember(sections) { arrangements.of(sections) }
}
