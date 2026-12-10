/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.GrooveChoice
import com.pandulapeter.campfire.presentation.ui.backing.GroovePickerTab
import com.pandulapeter.campfire.presentation.ui.backing.SongSectionGrooves
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.presentation.ui.groovePicker.GroovePickerSheet

/**
 * The groove picker of the section whose groove chip was selected ([SongBackingControls.pick]): the song's groove first,
 * which takes the section's own away, then every groove of the meter, the one picked written into the song's file at
 * once ([SongSectionGrooves]). No New groove, and the song's own groove is changed by Edit groove alone, which its
 * header offers once the built-in grooves are read: the picker closes and the groove sheet opens on the section's groove
 * ([SongBackingControls.grooveSheet]), stopping a backing the song plays.
 */
@Composable
internal fun SongGroovePickerHost(
    controls: SongBackingControls?,
    grooves: BackingGrooves,
    sectionGrooves: SongSectionGrooves,
) {
    val pick = controls?.pick ?: return
    val choices by grooves.choices.collectAsStateWithLifecycle()
    val builtIns by controls.builtIns.collectAsStateWithLifecycle()
    val ownGroove = pick.groove.takeIf { it.isOwn }
    GroovePickerSheet(
        choices = choices,
        style = ownGroove?.style,
        origin = ownGroove?.origin,
        timeSignature = pick.timeSignature,
        normalizeForSearch = grooves.normalizeForSearch,
        onPicked = { choice, tab -> pick.picked(sectionGrooves, choice, tab) },
        onNewGroove = null,
        isSongsGroovePicked = ownGroove == null,
        onSongsGroovePicked = { pick.picked(sectionGrooves, choice = null, tab = null) },
        onEditGroove = if (builtIns == null) {
            null
        } else {
            {
                // The picker clears its own pick once it has slid away, as for any other way it closes.
                println("Song groove sheet opened")
                controls.playback.stop(pick.fileName)
                controls.grooveSheet = pick
            }
        },
        onDismiss = { controls.pick = null },
    )
}

/** Writes [choice] (null for the song's groove, or a sung section's grid's) as the groove of the place picked for. */
private fun SongGroovePick.picked(sectionGrooves: SongSectionGrooves, choice: GrooveChoice?, tab: GroovePickerTab?) = when (place) {
    is BackingPlace.Grids -> sectionGrooves.pick(fileName, place.environments, choice, tab)
    is BackingPlace.Sung -> sectionGrooves.pickSung(fileName, place.ordinal, choice, tab)
}
