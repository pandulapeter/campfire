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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.presentation.localization.plainTextResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.groove_of_section
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.SongGrooveEditing
import com.pandulapeter.campfire.presentation.ui.backing.SongGrooveTarget
import com.pandulapeter.campfire.presentation.ui.backing.SongSectionGrooves
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import com.pandulapeter.campfire.presentation.ui.workbench.SongGrooveSheet

/**
 * The groove sheet ([SongBackingControls.grooveSheet]), opened on a groove of the song or on one new for the section it
 * was opened for ([songGrooveTargetOf]): a [SongGrooveEditing] over the text the song's file holds as it opens, built
 * here and started by an effect, gone with the sheet. However the sheet goes (its close button, a swipe, Escape, back, or
 * the screen leaving with it), its loop stops and the grooves edited are written once ([SongGrooveEditing.close]), as they
 * are when the app is paused meanwhile; the song's screen then draws the file as after a groove picked.
 */
@Composable
internal fun SongGrooveSheetHost(
    controls: SongBackingControls?,
    grooves: BackingGrooves,
    sectionGrooves: SongSectionGrooves,
    songTextStore: SongTextStore,
    controller: MetronomeController,
    subtitle: String,
) {
    val opening = controls?.grooveSheet ?: return
    val builtIns by controls.builtIns.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val sectionGrooveName = sectionLabelOf(opening.pick)?.let { plainTextResource(Res.string.groove_of_section, it) }
    val editing = remember(opening, builtIns != null) {
        val text = songTextStore.songTexts.value[opening.pick.fileName]
        val read = builtIns
        if (text == null || read == null) {
            null
        } else {
            SongGrooveEditing(
                scope = scope,
                fileName = opening.pick.fileName,
                fileText = text,
                playback = opening.pick.playback,
                builtIns = read,
                player = controller.backingPlayer,
                groove = opening.groove,
                target = songGrooveTargetOf(opening.pick),
                startingPoint = opening.start,
                sectionGrooveName = sectionGrooveName,
            )
        }
    }
    if (editing == null) {
        // The page's text is read before its groove chips are drawn, so this is a song whose file went meanwhile.
        LaunchedEffect(opening) {
            println("Song groove sheet not opened: the song's text is not read")
            // A backing handed over to the sheet would otherwise play on behind no sheet; nothing else can be playing.
            if (controller.backingPlayer.isPlaying.value) controller.backingPlayer.stop()
            controls.grooveSheet = null
        }
        return
    }
    DisposableEffect(editing) {
        editing.start(sectionGrooves)
        onDispose { editing.close(sectionGrooves) }
    }
    SongGrooveSheet(
        editing = editing,
        grooves = grooves,
        controller = controller,
        subtitle = subtitle,
        onDismiss = { controls.grooveSheet = null },
    )
}

/** The section [pick] names, which a groove created on its groove sheet is given. */
private fun songGrooveTargetOf(pick: SongGroovePick) = SongGrooveTarget(
    environments = (pick.place as? BackingPlace.Grids)?.environments.orEmpty(),
    sung = (pick.place as? BackingPlace.Sung)?.ordinal,
    timeSignature = pick.timeSignature,
    isAutomatic = !pick.groove.isOwn && pick.groove.name == null,
)

/** The label the section [pick] names shows, which a new groove made for it is named after, or null where it has none. */
private fun sectionLabelOf(pick: SongGroovePick): String? = when (val place = pick.place) {
    is BackingPlace.Grids -> ChordProGridSections.sectionsOf(pick.text).firstOrNull { it.environment == place.environments.firstOrNull() }?.label
    is BackingPlace.Sung -> ChordProSungSections.sectionsOf(pick.text).firstOrNull { it.sungOver?.ordinal == place.ordinal }?.let { it.sungOver?.name ?: it.label }
}?.takeIf { it.isNotBlank() }
