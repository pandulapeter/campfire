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

import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.metronome.api.model.TimeSignature

/**
 * One groove a [BackingLoop] plays, its tracks being the accompaniment's from [firstTrack] on, [trackCount] of them.
 *
 * @param name What the text names it by: a style's name as a writer writes it, or a built-in's id; null for the automatic
 *   style of the meter, which no text names. The groovebox's mix of a groove's tracks is kept by this name
 *   ([BackingTrackMixes]).
 */
data class BackingLoopGroove(
    val name: String?,
    val kind: BackingStyleKind,
    val firstTrack: Int,
    val trackCount: Int,
)

/**
 * The heard bars of one play of a [BackingLoop]: the grid [environment] (as `PlayableGrid.environment` numbers it), at its
 * own place or, where [sung] is not null, at the place of the lyric section whose directive has that ordinal (`SongPlay`),
 * from the loop's bar [firstBar], [bars] of them, played in the loop's groove at [groove] ([BackingLoop.grooves]).
 */
data class BackingLoopSpan(
    val environment: Int,
    val firstBar: Int,
    val bars: Int,
    val groove: Int,
    val sung: Int? = null,
)

/** A style a name resolved to, and what the breadcrumbs and the mix call it. */
internal data class ResolvedGroove(val name: String, val style: BackingStyle, val kind: BackingStyleKind)

/**
 * The grooves a text's sections play by name, each read once: the text's own style of a name before a built-in of that
 * id ([readBuiltIn]), and only one written for the meter of the section playing it and that this version can play
 * ([BackingStyle.needsNewerVersion]).
 */
internal class GrooveResolver(
    private val text: String,
    private val readBuiltIn: suspend (String) -> BackingStyle?,
) {
    private val resolved = mutableMapOf<String, ResolvedGroove?>()

    /**
     * The groove [name] names, or null where it names nothing there or nothing of [timeSignature]'s meter; `none`
     * ([ChordProBacking.isReservedName]) names silence.
     */
    suspend fun resolve(name: String?, timeSignature: TimeSignature): ResolvedGroove? {
        val trimmed = name?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (ChordProBacking.isReservedName(trimmed)) {
            // `none` names no groove: silence in the play's meter, never a groove of the file or a built-in. Custom, as it is
            // what the text names; with no track nothing is mixed or lit.
            val silence = BackingStyle(name = trimmed, tracks = emptyList(), beats = timeSignature.beats, unit = timeSignature.unit)
            return ResolvedGroove(name = trimmed, style = silence, kind = BackingStyleKind.CUSTOM)
        }
        val groove = if (trimmed in resolved) {
            resolved[trimmed]
        } else {
            val custom = ChordProBacking.styleIn(text, trimmed)
            when {
                // One this version cannot play is none here, the automatic style playing in its place, never a built-in of its name.
                custom?.needsNewerVersion == true -> null
                custom != null -> ResolvedGroove(name = custom.normalized().name, style = custom, kind = BackingStyleKind.CUSTOM)
                else -> readBuiltIn(trimmed)?.let { ResolvedGroove(name = trimmed, style = it, kind = BackingStyleKind.BUILT_IN) }
            }.also { resolved[trimmed] = it }
        }
        return groove?.takeIf { it.style.fits(timeSignature) }
    }
}
