/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.syntax

import com.pandulapeter.campfire.chordpro.backing.BackingNormalization
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.TAB_PLAY_KEY

/**
 * The parser's count of the song's tab environments ([ChordProLine.Tab.environment]) and what the directives inside each
 * say of its backing ([ChordProLine.Tab.isPlayed], [ChordProLine.Tab.style]). Those may stand anywhere in the block, after
 * some of its lines too, so they are kept per environment while it is read and set on all of its lines once the song is
 * ([applied]); an environment that holds no line has no number, and what its directives said goes with it.
 */
internal class TabEnvironmentReading {

    private var count = 0
    private var isOpenLeftOut = false
    private var openStyle: String? = null
    private val backings = mutableMapOf<Int, Backing>()

    private class Backing(val isPlayed: Boolean, val style: String?)

    /** The number of the environment whose line is being read, [continues] telling whether one of its lines came before. */
    fun environmentOf(continues: Boolean) = if (continues) count - 1 else count++

    /** An `{x_campfire_tab}` saying [value] inside the open environment: one leaving it out of the song's order counts. */
    fun readPlay(value: String?) {
        if (isLeftOut(value)) isOpenLeftOut = true
    }

    /** An `{x_campfire_style}` naming [name] (as written) inside the open environment: the first naming something counts. */
    fun readStyle(name: String?) {
        if (openStyle == null) openStyle = name?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }
    }

    /** The open environment ends, [hasLine] telling whether it held a line and so took the last number. */
    fun close(hasLine: Boolean) {
        if (hasLine && (isOpenLeftOut || openStyle != null)) backings[count - 1] = Backing(isPlayed = !isOpenLeftOut, openStyle)
        isOpenLeftOut = false
        openStyle = null
    }

    /** [blocks] with what each environment's directives said on every one of its lines. */
    fun applied(blocks: List<ChordProBlock>): List<ChordProBlock> = if (backings.isEmpty()) blocks else blocks.map { block ->
        if (block !is ChordProBlock.Section || block.lines.none { it is ChordProLine.Tab && it.environment in backings }) return@map block
        block.copy(
            lines = block.lines.map { line ->
                val backing = (line as? ChordProLine.Tab)?.let { backings[it.environment] } ?: return@map line
                line.copy(isPlayed = backing.isPlayed, style = backing.style)
            },
        )
    }

    companion object {

        /**
         * The value of `play` that leaves a tab out of the song's order, written by every writer: a tab plays at its place
         * without it, so `true`, still read, says what saying nothing says.
         */
        const val FALSE = "false"

        /** Whether an `{x_campfire_tab}` saying [value] leaves its tab out of the song's order: its `play`, or its whole value, is [FALSE]. */
        fun isLeftOut(value: String?) = value != null && ChordProKeyValues.read(value, TAB_PLAY_KEY)[TAB_PLAY_KEY].equals(FALSE, ignoreCase = true)
    }
}
