/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state

import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.SongFullscreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * A mode ends as the screen it belongs to is left or covered by another: the setlists' reordering, the songs' selection, and
 * a song's fullscreen mode. The view model registers [onBackStackChanged] with the navigator and [onBeforeDialogChange] with
 * the dialog host, and calls [start].
 *
 * @param songFullscreen The navigator's, asked for only on a change, since the navigator is built after this.
 */
class ModeEndings(
    private val endSetlistReordering: () -> Unit,
    private val endSongSelection: () -> Unit,
    private val songFullscreen: () -> SongFullscreen,
) {

    fun onBackStackChanged(stack: List<CampfireDestination>) {
        if (stack.lastOrNull() != CampfireDestination.Setlists) endSetlistReordering()
        // A tab tapped, a song opened by an import, the import screen: none of them may stand over a mode nobody can
        // see, so leaving the songs drops the selection, as the reorder mode is dropped with its screen.
        if (stack.lastOrNull() != CampfireDestination.Songs) endSongSelection()
        // The editor, an import: whoever went on to another screen comes back to the song as any other screen is come back to.
        songFullscreen().run { if (!isOnTop) end() }
    }

    fun onBeforeDialogChange(dialogType: DialogType?) {
        // Editing can rename the setlist's file, which is what the mode is keyed by, so it ends the mode as the other
        // ways of leaving the rows do rather than losing it to a name that has stopped existing.
        if (dialogType is DialogType.Export || dialogType is DialogType.DuplicateSetlist || dialogType is DialogType.EditSetlist) {
            endSetlistReordering()
        }
        // A screen of its own to whoever opens it, though no destination. The sheets leave the song in sight, and its mode on.
        if (dialogType is DialogType.Export) songFullscreen().end()
    }

    fun start(scope: CoroutineScope, isPerformanceModeEnabled: Flow<Boolean>) {
        scope.launch {
            // Performance mode leaves no row menu to start the mode from, and no way to act on what is ticked.
            isPerformanceModeEnabled.collect { if (it) endSongSelection() }
        }
    }
}
