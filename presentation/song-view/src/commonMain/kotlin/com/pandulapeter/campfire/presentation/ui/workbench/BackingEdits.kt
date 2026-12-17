/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraft
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText

/**
 * The Backing screen's way into its [session]'s draft, handing every text written to its player, heard from the next beat. Every
 * edit is a function of the draft as it is when it runs, not of the text the screen last drew: two edits handled before
 * the screen draws again would otherwise both start from the same text, and the second would drop the first.
 */
class BackingEdits(
    private val session: BackingSession,
) {

    /** Writes what [change] makes of the draft, one undo step with the edit before it where both name [merge]. */
    fun change(merge: Any? = null, change: (String) -> String) {
        session.draft.update(merge = merge, change = change)?.let(session::heard)
    }

    /** Makes [text], typed on the Text side, the draft, heard once typing rests, a run of typing one undo step ([BackingDraft.type]). */
    fun type(text: String) = session.draft.type(text = text, onSettled = session::heard)

    /** Names the draft's chords as the Visual side reads and writes them ([BackingDraftText.inStandardNotation]), nothing written where they are named so. */
    fun nameChordsInStandardNotation() {
        val typed = session.draft.current ?: return
        if (BackingDraftText.inStandardNotation(typed) != typed) change { BackingDraftText.inStandardNotation(it) }
    }

    /** The reading of [text], the draft's own where [text] is the last text it wrote ([BackingDraft.readingOf]). */
    fun readingOf(text: String) = session.draft.readingOf(text)

    /**
     * Writes what [edit] makes of the style edited (the song's, or one a section plays, [BackingSession.editedStyle]) and its grid, every
     * section playing it hearing the change, one undo step with the edit before it where both name [merge]; nothing where
     * the draft has no style.
     */
    internal fun changeStyle(merge: Any? = null, edit: (BackingStyle, StepGrid) -> BackingStyle) = change(merge) { current ->
        val style = session.draft.readingOf(current).styleNamed(session.editedStyleName.value)
        if (style == null) current else BackingDraftText.withEditedStyle(current, edit(style, stepGridOf(style)))
    }

    /** The style a run of [changePatternBars] began with, and the text its last press wrote. */
    private var patternRun: Pair<BackingStyle, String>? = null

    /**
     * Makes the patterns of the style edited [bars] bars long ([withPatternBars]). A press right after another makes them
     * from the patterns as they were before the first, so a bar one press took off comes back with the next.
     */
    internal fun changePatternBars(bars: Int) = change(PatternBarSteps) { current ->
        val style = session.draft.readingOf(current).styleNamed(session.editedStyleName.value) ?: return@change current
        val start = patternRun?.takeIf { (start, written) -> written == current && start.name == style.name }?.first ?: style
        BackingDraftText.withEditedStyle(current, start.withPatternBars(stepGridOf(start), bars)).also { patternRun = start to it }
    }
}
