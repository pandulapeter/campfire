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
 * New style for a song's session: a copy of [start] (a starting point picked, or a blank style), the song's own, made
 * the style of [target], or the song's style where the song has none and the section plays the automatic style; made for
 * the song where it has a style (the editor's side panel, [SongStyleTarget.isSong]), a style it holds that nothing plays
 * yet. The style edited becomes the new one, one undo step ([merge] the step's). It is named for its section
 * ([sectionStyleName], "Chorus style"), or where the section has no label or the style becomes the song's, as its
 * starting point (a blank one "New style"), apart from every style the song holds ([numberedStyleName]). Its name,
 * which the caller asks to be changed next; null where the draft is not read yet.
 */
fun BackingSession.createSongStyle(start: StyleStart, target: SongStyleTarget, sectionStyleName: String?, merge: Any): String? {
    val text = draft.current ?: return null
    val reading = draft.readingOf(text)
    val taken = reading.heldStyles.map { it.name } + reading.referencedStyles
    val tab = (start as? StyleStart.StartingPoint)?.tab
    println("Song style created: ${tab?.name?.lowercase() ?: "blank"}")
    val isSongs = reading.style == null && target.isAutomatic && reading.timeSignature == target.timeSignature
    val startName = when (start) {
        is StyleStart.Blank -> start.name
        is StyleStart.StartingPoint -> start.choice.style.normalized().name
    }
    val name = numberedStyleName(sectionStyleName?.takeUnless { isSongs } ?: startName, taken)
    val style = when (start) {
        is StyleStart.Blank -> BackingStyle(name = name, tracks = emptyList(), beats = target.timeSignature.beats, unit = target.timeSignature.unit)
        is StyleStart.StartingPoint -> start.choice.style.normalized().copy(name = name)
    }
    val choice = StyleChoice(style = style, origin = (start as? StyleStart.StartingPoint)?.choice?.origin, description = null)
    when {
        isSongs -> {
            edit(null)
            if (tab == null) newStyle(style.name, merge = merge) else pick(choice, tab, merge = merge)
        }
        target.sung != null -> pickForSung(target.sung, choice, tab, merge = merge)
        target.isSong -> pickHeld(choice, tab, merge = merge)
        else -> pickForSections(target.environments, choice, tab, merge = merge)
    }
    return style.name
}

/**
 * The song's style named [from] named [name] wherever the song names it ([withStyleRenamed]), one undo step ([merge]
 * the step's where it joins one), still the style edited where it was; nothing where the name is taken
 * ([isStyleNameFree]) or the draft is not read yet.
 */
fun BackingSession.renameSongStyle(from: String, name: String, builtIns: List<Pair<String, BackingStyle>>, merge: Any? = null) {
    val text = draft.current ?: return
    if (!isStyleNameFree(draft.readingOf(text), from, name, builtIns)) return
    rename(from = from, to = BackingStyle(name = name, tracks = emptyList()).normalized().name, merge = merge) { withStyleRenamed(it, from, name, builtIns) }
}
