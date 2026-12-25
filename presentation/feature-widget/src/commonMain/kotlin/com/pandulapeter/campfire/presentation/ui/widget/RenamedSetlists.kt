/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.widget

/**
 * The setlist a widget pinned to [fileName] shows: the one filed under it, else the one it was renamed to
 * ([WidgetSnapshot.renamedSetlists]), or null where the library has neither.
 */
internal fun WidgetSnapshot.pinnedSetlist(fileName: String): WidgetSnapshot.Setlist? =
    setlists.firstOrNull { it.fileName == fileName }
        ?: renamedSetlists[fileName]?.let { renamed -> setlists.firstOrNull { it.fileName == renamed } }

/**
 * This snapshot with the setlists renamed since [previous], the one the widgets had until now, added to the renames that
 * one already knew ([WidgetSnapshot.renamedSetlists]).
 *
 * A setlist's file follows its title, and nothing says that one was renamed: a rename made on another device arrives as a
 * deletion and a new file. So a setlist gone and one that appeared are taken for the same one where each is the only such
 * one with its songs. Its title and its day are no part of that, since both can be edited at once.
 *
 * A rename to a setlist since deleted is kept, for the setlist may be restored; one from a name that is a setlist's again
 * is not, and an emptied library forgets them all.
 */
internal fun WidgetSnapshot.withRenamesSince(previous: WidgetSnapshot?): WidgetSnapshot {
    if (previous == null || (songs.isEmpty() && setlists.isEmpty())) return this
    val fileNames = setlists.mapTo(mutableSetOf()) { it.fileName }
    val previousFileNames = previous.setlists.mapTo(mutableSetOf()) { it.fileName }
    val appeared = setlists.filter { it.fileName !in previousFileNames }.groupBy { it.songFileNames }
    val renames = previous.setlists.filter { it.fileName !in fileNames }.groupBy { it.songFileNames }.mapNotNull { (songFileNames, gone) ->
        val renamed = appeared[songFileNames]?.singleOrNull()
        if (renamed == null || gone.size > 1) null else gone.single().fileName to renamed.fileName
    }.toMap()
    val known = previous.renamedSetlists.mapValues { (_, fileName) -> renames[fileName] ?: fileName }
    return copy(renamedSetlists = (known + renames).filterKeys { it !in fileNames })
}
