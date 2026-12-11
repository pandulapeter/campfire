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

/**
 * New groove for a song's session: a copy of [start] (a starting point picked, or a blank groove), the song's own, made
 * the groove of [target], or the song's groove where the song has none and the section plays the automatic style; made for
 * the song where it has a groove (the editor's side panel, [SongGrooveTarget.isSong]), a groove it holds that nothing plays
 * yet. The groove edited becomes the new one, one undo step ([merge] the step's). It is named for its section
 * ([sectionGrooveName], "Chorus groove"), or where the section has no label or the groove becomes the song's, as its
 * starting point (a blank one "New groove"), apart from every groove the song holds ([numberedGrooveName]). Its name,
 * which the caller asks to be changed next; null where the draft is not read yet.
 */
fun BackingSession.createSongGroove(start: GrooveStart, target: SongGrooveTarget, sectionGrooveName: String?, merge: Any): String? {
    val text = draft.current ?: return null
    val reading = draft.readingOf(text)
    val taken = reading.heldGrooves.map { it.name } + reading.referencedGrooves
    val tab = (start as? GrooveStart.StartingPoint)?.tab
    println("Song groove created: ${tab?.name?.lowercase() ?: "blank"}")
    val isSongs = reading.style == null && target.isAutomatic && reading.timeSignature == target.timeSignature
    val startName = when (start) {
        is GrooveStart.Blank -> start.name
        is GrooveStart.StartingPoint -> start.choice.style.normalized().name
    }
    val name = numberedGrooveName(sectionGrooveName?.takeUnless { isSongs } ?: startName, taken)
    val style = when (start) {
        is GrooveStart.Blank -> BackingStyle(name = name, tracks = emptyList(), beats = target.timeSignature.beats, unit = target.timeSignature.unit)
        is GrooveStart.StartingPoint -> start.choice.style.normalized().copy(name = name)
    }
    val choice = GrooveChoice(style = style, origin = (start as? GrooveStart.StartingPoint)?.choice?.origin, description = null)
    when {
        isSongs -> {
            edit(null)
            if (tab == null) newGroove(style.name, merge = merge) else pick(choice, tab, merge = merge)
        }
        target.sung != null -> pickForSung(target.sung, choice, tab, merge = merge)
        target.isSong -> pickHeld(choice, tab, merge = merge)
        else -> pickForSections(target.environments, choice, tab, merge = merge)
    }
    return style.name
}

/**
 * The song's groove named [from] named [name] wherever the song names it ([withGrooveRenamed]), one undo step ([merge]
 * the step's where it joins one), still the groove edited where it was; nothing where the name is taken
 * ([isGrooveNameFree]) or the draft is not read yet.
 */
fun BackingSession.renameSongGroove(from: String, name: String, builtIns: List<Pair<String, BackingStyle>>, merge: Any? = null) {
    val text = draft.current ?: return
    if (!isGrooveNameFree(draft.readingOf(text), from, name, builtIns)) return
    rename(from = from, to = BackingStyle(name = name, tracks = emptyList()).normalized().name, merge = merge) { withGrooveRenamed(it, from, name, builtIns) }
}
