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
 * yet. The style edited becomes the new one, one undo step ([merge] the step's). It is named by [names]
 * ([NewStyleNames.of]), apart from every style the song holds ([numberedStyleName]). Its name, which the caller asks to be
 * changed next; null where the draft is not read yet.
 */
fun BackingSession.createSongStyle(start: StyleStart, target: SongStyleTarget, names: NewStyleNames, merge: Any): String? {
    val text = draft.current ?: return null
    val reading = draft.readingOf(text)
    val taken = reading.heldStyles.map { it.name } + reading.referencedStyles
    val tab = (start as? StyleStart.StartingPoint)?.tab
    println("Song style created: ${tab?.name?.lowercase() ?: "blank"}")
    // A tab naming no style plays none, never the song's, so a style made for it is its own.
    val isSongs = target.tab == null && reading.style == null && target.isAutomatic && reading.timeSignature == target.timeSignature
    val name = numberedStyleName(names.of(start, isSongs), taken)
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
        target.tune != null -> pickForTune(target.tune, choice, tab, merge = merge)
        target.tab != null -> pickForTab(target.tab, choice, tab, merge = merge)
        target.isSong -> pickHeld(choice, tab, merge = merge)
        else -> pickForSections(target.environments, choice, tab, merge = merge)
    }
    return style.name
}

/**
 * Duplicate: a copy of the song's style named [styleName], written in full under a name of its own ([duplicateStyleNameOf]),
 * every line of its block with it (the tracks put aside with `#` too), held by the song with nothing playing it, as a
 * style added from the starting points is ([BackingSession.pickHeld]); no origin, the copy being the song's own. The
 * original and every part naming it stay as they were, and the style edited becomes the copy, one undo step ([merge] the
 * step's). Its name, which the caller asks to be changed next; null where the draft is not read yet or holds no such
 * style.
 */
fun BackingSession.duplicateSongStyle(styleName: String, merge: Any): String? {
    val text = draft.current ?: return null
    val reading = draft.readingOf(text)
    val original = reading.heldStyles.firstOrNull { it.name == styleName } ?: return null
    val taken = reading.heldStyles.map { it.name } + reading.referencedStyles
    val copy = original.normalized().copy(name = duplicateStyleNameOf(original.name, taken))
    println("Song style duplicated")
    pickHeld(StyleChoice(style = copy, origin = null, description = null), tab = null, merge = merge)
    return copy.name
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
