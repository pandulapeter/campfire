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

import com.pandulapeter.campfire.presentation.ui.state.setlists.setlistRenames

/**
 * The setlist a widget pinned to [fileName] shows: the one filed under it, else the one it was renamed to
 * ([WidgetSnapshot.renamedSetlists]), or null where the library has neither. A new setlist given the former name is the one
 * shown: the widget's own settings name it, as does every link to that name, and a name used again for each gig is the likelier
 * reason for one.
 */
internal fun WidgetSnapshot.pinnedSetlist(fileName: String): WidgetSnapshot.Setlist? =
    setlists.firstOrNull { it.fileName == fileName }
        ?: renamedSetlists[fileName]?.let { renamed -> setlists.firstOrNull { it.fileName == renamed } }

/**
 * This snapshot with the setlists renamed since [previous] ([setlistRenames]), the one the widgets had until now, added to
 * the renames that one already knew ([WidgetSnapshot.renamedSetlists]).
 *
 * A rename to a setlist since deleted is kept, for the setlist may be restored; one from a name that is a setlist's again
 * is not, and an emptied library forgets them all.
 */
internal fun WidgetSnapshot.withRenamesSince(previous: WidgetSnapshot?): WidgetSnapshot {
    if (previous == null || (songs.isEmpty() && setlists.isEmpty())) return this
    val fileNames = setlists.mapTo(mutableSetOf()) { it.fileName }
    val renames = setlistRenames(
        previous = previous.setlists.associate { it.fileName to it.songFileNames },
        current = setlists.associate { it.fileName to it.songFileNames },
    )
    val known = previous.renamedSetlists.mapValues { (_, fileName) -> renames[fileName] ?: fileName }
    return copy(renamedSetlists = (known + renames).filterKeys { it !in fileNames })
}
