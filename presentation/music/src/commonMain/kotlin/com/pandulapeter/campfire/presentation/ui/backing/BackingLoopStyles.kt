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
 * One style a [BackingLoop] plays, its tracks being the accompaniment's from [firstTrack] on, [trackCount] of them.
 *
 * @param name What the text names it by: a style's name as a writer writes it, or a built-in's id; null for the automatic
 *   style of the meter, which no text names. The groovebox's mix of a style's tracks is kept by this name
 *   ([BackingTrackMixes]).
 */
data class BackingLoopStyle(
    val name: String?,
    val kind: BackingStyleKind,
    val firstTrack: Int,
    val trackCount: Int,
)

/**
 * The heard bars of one play of a [BackingLoop]: the grid [environment] (as `PlayableGrid.environment` numbers it), at its
 * own place or, where [sung] is not null, at the place of the lyric section whose directive has that ordinal (`SongPlay`),
 * from the loop's bar [firstBar], [bars] of them, played in the loop's style at [styleIndex] ([BackingLoop.styles]).
 *
 * @param isTab Whether [environment] is a tab's (`PlayableTab.environment`, counted apart from the grids, so tab 0 and
 *   grid 0 are two plays): the loop's bar `firstBar + k` then plays the tab's heard bar `k` (`PlayableTab.bars`).
 * @param isTune Whether [environment] is an ABC tune's (`PlayableTune.environment`, counted apart likewise).
 */
data class BackingLoopSpan(
    val environment: Int,
    val firstBar: Int,
    val bars: Int,
    val styleIndex: Int,
    val sung: Int? = null,
    val isTab: Boolean = false,
    val isTune: Boolean = false,
)

/** A style a name resolved to, and what the breadcrumbs and the mix call it. */
internal data class ResolvedStyle(val name: String, val style: BackingStyle, val kind: BackingStyleKind)

/**
 * The styles a text's sections play by name, each read once: the text's own style of a name before a built-in of that
 * id ([readBuiltIn]), and only one written for the meter of the section playing it and that this version can play
 * ([BackingStyle.needsNewerVersion]).
 */
internal class StyleResolver(
    private val text: String,
    private val readBuiltIn: suspend (String) -> BackingStyle?,
) {
    private val resolved = mutableMapOf<String, ResolvedStyle?>()

    /**
     * The style [name] names, or null where it names nothing there or nothing of [timeSignature]'s meter; `none`
     * ([ChordProBacking.isReservedName]) names silence.
     */
    suspend fun resolve(name: String?, timeSignature: TimeSignature): ResolvedStyle? {
        val trimmed = name?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        // `none` names no style: silence in the play's meter, never a style of the file or a built-in.
        if (ChordProBacking.isReservedName(trimmed)) return silenceNamed(trimmed, timeSignature)
        val found = if (trimmed in resolved) {
            resolved[trimmed]
        } else {
            val custom = ChordProBacking.styleIn(text, trimmed)
            when {
                // One this version cannot play is none here, the automatic style playing in its place, never a built-in of its name.
                custom?.needsNewerVersion == true -> null
                custom != null -> ResolvedStyle(name = custom.normalized().name, style = custom, kind = BackingStyleKind.CUSTOM)
                else -> readBuiltIn(trimmed)?.let { ResolvedStyle(name = trimmed, style = it, kind = BackingStyleKind.BUILT_IN) }
            }.also { resolved[trimmed] = it }
        }
        return found?.takeIf { it.style.fits(timeSignature) }
    }

    /** No band at all in [timeSignature]'s meter: what a tab naming no style, or none that fits, is heard over. */
    fun none(timeSignature: TimeSignature) = silenceNamed(NONE, timeSignature)

    /** A style of no track named [name]: custom, as it is what the text names; with no track nothing is mixed or lit. */
    private fun silenceNamed(name: String, timeSignature: TimeSignature) = ResolvedStyle(
        name = name,
        style = BackingStyle(name = name, tracks = emptyList(), beats = timeSignature.beats, unit = timeSignature.unit),
        kind = BackingStyleKind.CUSTOM,
    )
}

/** The name `ChordProBacking.isReservedName` keeps for no style, so no style of a text is ever named so. */
private const val NONE = "none"
