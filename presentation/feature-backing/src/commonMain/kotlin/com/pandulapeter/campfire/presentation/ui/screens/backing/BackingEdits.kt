/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.presentation.ui.backing.GrooveChoice
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraft
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayer

/**
 * The Backing screen's way into its [draft], handing every text written to the [player], heard from the next beat. Every
 * edit is a function of the draft as it is when it runs, not of the text the screen last drew: two edits handled before
 * the screen draws again would otherwise both start from the same text, and the second would drop the first.
 */
internal class BackingEdits(
    private val draft: BackingDraft,
    private val player: BackingPlayer,
) {

    /** Writes what [change] makes of the draft, one undo step with the edit before it where both name [merge]. */
    fun change(merge: Any? = null, change: (String) -> String) {
        draft.update(merge = merge, change = change)?.let(player::update)
    }

    /** Loads a copy of [choice]'s style onto the draft, its origin the draft's, one undo step with it ([BackingDraft.pick]). */
    fun pick(choice: GrooveChoice) {
        draft.pick(choice.origin) { current -> BackingDraftText.withStyle(current, choice.style) }?.let(player::update)
    }

    /** Makes [text], typed on the Text side, the draft, heard once typing rests, a run of typing one undo step ([BackingDraft.type]). */
    fun type(text: String) = draft.type(text = text, onSettled = player::update)

    /** The reading of [text], the draft's own where [text] is the last text it wrote ([BackingDraft.readingOf]). */
    fun readingOf(text: String) = draft.readingOf(text)

    /** Writes what [edit] makes of the draft's style and its grid; nothing where the draft has no style. */
    fun changeStyle(edit: (BackingStyle, StepGrid) -> BackingStyle) = change { current ->
        val style = draft.readingOf(current).style
        if (style == null) current else BackingDraftText.withEditedStyle(current, edit(style, stepGridOf(style)))
    }
}
