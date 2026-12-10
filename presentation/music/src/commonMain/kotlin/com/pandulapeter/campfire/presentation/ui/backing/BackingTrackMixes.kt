/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking

/**
 * The groovebox's [BackingTrackMix] of each groove a chart plays, by the name the text names the groove by
 * ([BackingLoopGroove.name]): a section playing a groove of its own is heard in that groove's mix, and a track muted in
 * one groove leaves the same place in another heard.
 */
@Immutable
data class BackingTrackMixes(val byGroove: Map<String, BackingTrackMix> = emptyMap()) {

    /** The mix of the groove named [groove]; an empty one for none, or for the automatic style ([groove] null). */
    fun of(groove: String?) = groove?.let(byGroove::get) ?: BackingTrackMix()

    /** These mixes with the groove named [groove]'s changed by [change]; none changed for the automatic style. */
    fun with(groove: String?, change: BackingTrackMix.() -> BackingTrackMix): BackingTrackMixes {
        groove ?: return this
        val changed = of(groove).change()
        return copy(byGroove = if (changed == BackingTrackMix()) byGroove - groove else byGroove + (groove to changed))
    }

    /** These mixes without the groove named [groove]'s, as a groove replaced by another clears the mix it was set for. */
    fun without(groove: String?) = if (groove == null) this else copy(byGroove = byGroove - groove)

    /**
     * These mixes across a move through the history from the text [before], the groove [from] edited there, to [after],
     * the groove [to] edited there, where the move named the groove anew (an undone or redone rename: [from] gone from
     * [after], [to] new in it): its mix kept under its name there, as a rename changes no track. Null for any other move,
     * which [alignedTo] keeps in step, and which would drop a renamed groove's mix.
     */
    fun followingRename(before: String?, after: String, from: String?, to: String?): BackingTrackMixes? {
        if (before == null || from == null || to == null || from == to) return null
        val isRenamed = ChordProBacking.styleIn(before, from) != null && ChordProBacking.styleIn(after, from) == null &&
            ChordProBacking.styleIn(after, to) != null && ChordProBacking.styleIn(before, to) == null
        return if (isRenamed) renamed(from = from, to = to) else null
    }

    /** These mixes with the one of the groove [from] kept as the one of [to], which the groove is now named. */
    fun renamed(from: String, to: String) = byGroove[from]?.let { copy(byGroove = byGroove - from + (to to it)) } ?: this

    /**
     * These mixes kept in step with a draft that an undo or a redo turned from [before] into [after], each groove's as
     * [BackingTrackMix.alignedTo] keeps one in step with its style: a groove gone clears its mix.
     */
    fun alignedTo(before: String?, after: String): BackingTrackMixes = copy(
        byGroove = byGroove.mapValues { (name, mix) ->
            mix.alignedTo(before = before?.let { ChordProBacking.styleIn(it, name) }, after = ChordProBacking.styleIn(after, name))
        }.filterValues { it != BackingTrackMix() },
    )
}
