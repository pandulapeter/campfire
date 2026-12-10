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

import androidx.compose.runtime.Immutable

/**
 * A line under a section's name ([SectionHead]), the names in it of other parts [links] to them, so that a part played
 * over a grid's bars and the grid it is played over are a press apart (`HeadNoteText`).
 */
@Immutable
internal data class HeadNote(val text: String, val links: List<HeadNoteLink> = emptyList())

/** The [name] of the part [target] names at [start] until [end] in a [HeadNote]'s text. */
@Immutable
internal data class HeadNoteLink(val start: Int, val end: Int, val name: String, val target: PartJump)

/**
 * The note [text] with each of the [named] parts' names in it linked to the part, found in their order, each after the
 * one before it (two parts may share a name, a sentence of another language may hold the same word); a name not found is
 * left unlinked.
 */
internal fun headNoteOf(text: String, named: List<Pair<String, PartJump>>): HeadNote {
    var from = 0
    val links = named.mapNotNull { (name, target) ->
        val start = text.indexOf(name, from).takeIf { name.isNotEmpty() && it >= 0 } ?: return@mapNotNull null
        from = start + name.length
        HeadNoteLink(start = start, end = from, name = name, target = target)
    }
    return HeadNote(text = text, links = links)
}
