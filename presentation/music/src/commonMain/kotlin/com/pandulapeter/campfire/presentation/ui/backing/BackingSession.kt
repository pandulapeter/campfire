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

/**
 * A text the Backing screen edits and plays: the groovebox's own draft, or Edit backing's working text, a song's whole
 * file. Each is a [draft] played by the one [player], through [played], what the player hears of a text: the text
 * itself for the groovebox, the song at the tempo it plays at on this device for Edit backing, whose tempo is never
 * written into the file.
 */
class BackingSession(
    val draft: BackingDraft,
    val player: BackingPlayer,
    private val played: (String) -> String,
) {

    /** Hands [text], a text the draft wrote, to the player, heard from the next beat as every edit is. */
    fun heard(text: String) = player.update(played(text))

    /** Plays the draft as it is settled, or stops the backing playing. */
    fun toggle() {
        if (player.isPlaying.value) player.stop() else draft.settled.value?.let { player.start(played(it)) }
    }

    /**
     * New groove: a blank groove named [name] in place of the draft's ([BackingDraftText.withNewGroove]), everything else
     * of the draft kept, with no origin, so that Save asks a name; one undo step, never confirmed, the session's mix
     * cleared with the style it was set for. Unlike Start over, which puts back the whole starting draft.
     */
    fun newGroove(name: String) {
        println("Backing new groove")
        draft.pick(origin = null) { BackingDraftText.withNewGroove(it, name) }?.let { text ->
            player.updateTrackMix { BackingTrackMix() }
            heard(text)
        }
    }

    /** Undoes the last edit, from its button or its keys; answers whether there was one. */
    fun undo() = move(move = draft::undo, breadcrumb = "Backing edit undone")

    /** Makes the last undone edit again, from its button or its keys; answers whether there was one. */
    fun redo() = move(move = draft::redo, breadcrumb = "Backing edit redone")

    /**
     * Moves the draft through its history, keeping the session's mix in step with the tracks it then has
     * ([BackingTrackMix.alignedTo]), and hands it to the player.
     */
    private fun move(move: () -> String?, breadcrumb: String): Boolean {
        val before = draft.current
        val after = move() ?: return false
        println(breadcrumb)
        player.updateTrackMix { alignedTo(before = before?.let(BackingDraftText::styleOf), after = BackingDraftText.styleOf(after)) }
        heard(after)
        return true
    }
}
