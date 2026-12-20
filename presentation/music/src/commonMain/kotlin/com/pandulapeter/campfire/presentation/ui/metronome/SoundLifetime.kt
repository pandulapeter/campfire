/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination

/**
 * Sound and listening end with what they were started on: the click with its screen, the tuner with its tab or the
 * song its sheet is over, a scale or a chord with its sheet. The view model registers [onBackStackChanged] with the navigator and
 * [onBeforeDialogChange] with the dialog host. Every stop of the click goes through [stopSound], which also ends a backing
 * still being arranged, one the engine does not carry yet; [coverSound] says whether a sheet or screen that stopped it is
 * up, under which nothing from outside (the media session's Play) may start it again.
 */
class SoundLifetime(
    private val stopSound: () -> Unit,
    private val stopTuner: () -> Unit,
    private val stopPhrase: () -> Unit,
    private val coverSound: (Boolean) -> Unit,
    private val dismissTunerSheet: () -> Unit,
) {

    fun onBackStackChanged(previousTop: CampfireDestination?, stack: List<CampfireDestination>) {
        // The three screens that hold a metronome are the three it can be stopped from, so a click (and a backing, a
        // layer of the same engine) never outlives the one it was started on: the editor opened over a song, a song
        // closed, a tab selected, all stop it - and so does a different screen arriving on top, a song opened over the
        // Metronome tab, the Backing screen, or another song, which holds a metronome but not the one that was started.
        // The engine's stop fades the sound out before it lets the output go, so none of these is heard as a pop. The panel the click was played from is a preference and stays
        // where the user put it, so the next song is read to a click without asking for the instrument again.
        if (isMetronomeScreenLeft(previousTop = previousTop, top = stack.lastOrNull())) stopSound()
        // Nothing of the tuner outlives the screen it is used on: the tab, or the song its sheet is opened over. The
        // screen starts it again once it is composed, and only that screen does - which a sheet left over another screen
        // never is, so the sheet goes with the song it was opened over.
        if (previousTop?.contentKey != stack.lastOrNull()?.contentKey) {
            stopTuner()
            dismissTunerSheet()
        }
    }

    fun onBeforeDialogChange(previousDialog: DialogType?, dialogType: DialogType?) {
        // The export screen covers the song the click is played from as a screen of its own would, and leaves no way
        // to stop it, so it stops a click the way pushing a destination does (see navigator.updateBackStack). The tuner sheet
        // listens to the room through the audio session the click plays in, and the two never hold the audio together.
        val isCovering = dialogType is DialogType.Export || dialogType is DialogType.Tuner
        if (isCovering) stopSound()
        if (isCovering != (previousDialog is DialogType.Export || previousDialog is DialogType.Tuner)) coverSound(isCovering)
        // The tuner sheet listens for as long as it is up and not a moment longer, as the Tuner tab does.
        if (previousDialog is DialogType.Tuner && dialogType !is DialogType.Tuner) stopTuner()
        // A scale or a chord plays only under the sheet that shows it: closed, or covered by another sheet (a chord's over
        // a scale's, a scale's over a chord's), it stops.
        if (previousDialog.playsPhrase && dialogType != previousDialog) stopPhrase()
    }
}

/**
 * The [SoundLifetime] of [metronomeController]'s sound (the click, its backing, and the phrases) besides the tuner's, the
 * controller read only when one is acted on, since it is built after the navigator and the dialog host this serves.
 */
fun soundLifetimeOf(metronomeController: () -> MetronomeController, stopTuner: () -> Unit, dismissTunerSheet: () -> Unit) = SoundLifetime(
    stopSound = { metronomeController().stopSound() },
    stopTuner = stopTuner,
    stopPhrase = { metronomeController().phrasePlayer.stop() },
    coverSound = { metronomeController().songBackingPlayback.setCovered(it) },
    dismissTunerSheet = dismissTunerSheet,
)

/** Whether this is a sheet that plays its notes: a scale's, or a chord's, from a song or the Chords tab. */
internal val DialogType?.playsPhrase get() = this is DialogType.Scale || this is DialogType.ChordShape || this is DialogType.ChordReference
