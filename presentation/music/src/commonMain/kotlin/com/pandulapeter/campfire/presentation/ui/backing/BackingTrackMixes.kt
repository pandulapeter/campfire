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
 * The groovebox's [BackingTrackMix] of each style a chart plays, by the name the text names the style by
 * ([BackingLoopStyle.name]): a section playing a style of its own is heard in that style's mix, and a track muted in
 * one style leaves the same place in another heard.
 */
@Immutable
data class BackingTrackMixes(val byStyle: Map<String, BackingTrackMix> = emptyMap()) {

    /** The mix of the style named [styleName]; an empty one for none, or for the automatic style ([styleName] null). */
    fun of(styleName: String?) = styleName?.let(byStyle::get) ?: BackingTrackMix()

    /** These mixes with the style named [styleName]'s changed by [change]; none changed for the automatic style. */
    fun with(styleName: String?, change: BackingTrackMix.() -> BackingTrackMix): BackingTrackMixes {
        styleName ?: return this
        val changed = of(styleName).change()
        return copy(byStyle = if (changed == BackingTrackMix()) byStyle - styleName else byStyle + (styleName to changed))
    }

    /** How loud the tracks of each style play, by its name, the styles heard in full left out: what outlasts the session. */
    val volumes get() = byStyle.mapValues { (_, mix) -> mix.tracks.map { it.volume }.dropLastWhile { it == 1f } }.filterValues { it.isNotEmpty() }

    /** These mixes without the style named [styleName]'s, as a style replaced by another clears the mix it was set for. */
    fun without(styleName: String?) = if (styleName == null) this else copy(byStyle = byStyle - styleName)

    /**
     * These mixes across a move through the history from the text [before], the style [from] edited there, to [after],
     * the style [to] edited there, where the move named the style anew (an undone or redone rename: [from] gone from
     * [after], [to] new in it): its mix kept under its name there, as a rename changes no track. Null for any other move,
     * which [alignedTo] keeps in step, and which would drop a renamed style's mix.
     */
    fun followingRename(before: String?, after: String, from: String?, to: String?): BackingTrackMixes? {
        if (before == null || from == null || to == null || from == to) return null
        val isRenamed = ChordProBacking.styleIn(before, from) != null && ChordProBacking.styleIn(after, from) == null &&
            ChordProBacking.styleIn(after, to) != null && ChordProBacking.styleIn(before, to) == null
        return if (isRenamed) renamed(from = from, to = to) else null
    }

    /** These mixes with the one of the style [from] kept as the one of [to], which the style is now named. */
    fun renamed(from: String, to: String) = byStyle[from]?.let { copy(byStyle = byStyle - from + (to to it)) } ?: this

    /**
     * These mixes kept in step with a draft that an undo or a redo turned from [before] into [after], each style's as
     * [BackingTrackMix.alignedTo] keeps one in step with its style: a style gone clears its mix.
     */
    fun alignedTo(before: String?, after: String): BackingTrackMixes = copy(
        byStyle = byStyle.mapValues { (name, mix) ->
            mix.alignedTo(before = before?.let { ChordProBacking.styleIn(it, name) }, after = ChordProBacking.styleIn(after, name))
        }.filterValues { it != BackingTrackMix() },
    )

    companion object {

        /** The mixes a session starts with from the [volumes] kept ([BackingTrackMixes.volumes]): nothing muted or soloed. */
        fun ofVolumes(volumes: Map<String, List<Float>>) =
            BackingTrackMixes(volumes.mapValues { (_, levels) -> BackingTrackMix(levels.map { BackingTrackLevel(volume = it) }) })
    }
}
