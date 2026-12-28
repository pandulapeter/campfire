/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.campfire.presentation.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import kotlinx.browser.window
import org.w3c.dom.events.Event
import org.w3c.dom.events.KeyboardEvent
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.unsafeCast

/**
 * The shortcuts of a letter alone: M starts and stops the metronome (`MetronomeController.toggleMetronomeByKey`), T taps
 * the Metronome tab's tempo (`tapTempoByKey`), U opens the tuner over a song ([openTunerByKey]), F makes the song
 * fullscreen ([toggleSongFullscreenByKey]), and B blacks out the audience screen ([toggleBlackoutByKey]). Unlike the
 * search shortcut this listens in the bubbling phase and leaves alone whatever Compose already handled or what is typed into a field (the hidden
 * input of a focused text field), so that the key only acts where it would otherwise do nothing.
 */
@Composable
internal fun PlainKeyShortcutsEffect(viewModel: CampfireViewModel) = DisposableEffect(viewModel) {
    val listener: (Event) -> Unit = listener@{ event ->
        val keyEvent = event.unsafeCast<KeyboardEvent>()
        if (keyEvent.defaultPrevented || isTypingTarget(keyEvent)) return@listener
        val shortcut = when (keyEvent.code) {
            "KeyM" -> KeyShortcut.METRONOME
            "KeyT" -> KeyShortcut.TAP_TEMPO
            "KeyU" -> KeyShortcut.TUNER
            "KeyF" -> KeyShortcut.FULLSCREEN
            "KeyB" -> KeyShortcut.BLACKOUT
            else -> return@listener
        }
        val isShortcut = shortcut.chord.matches(
            key = shortcut.chord.key,
            isCtrlOrMeta = keyEvent.ctrlKey || keyEvent.metaKey,
            isShift = keyEvent.shiftKey,
            isAlt = keyEvent.altKey,
        )
        // A held key repeats its key-down; only the first press is a request, the rest would start and stop the click
        // thirty times a second.
        if (!isShortcut || keyEvent.repeat) return@listener
        val metronomeController = viewModel.metronomeController
        val isDone = when (shortcut) {
            KeyShortcut.METRONOME -> metronomeController.toggleMetronomeByKey()
            KeyShortcut.TAP_TEMPO -> metronomeController.tapTempoByKey()
            KeyShortcut.FULLSCREEN -> viewModel.toggleSongFullscreenByKey()
            KeyShortcut.BLACKOUT -> viewModel.toggleBlackoutByKey()
            else -> viewModel.openTunerByKey()
        }
        if (isDone) keyEvent.preventDefault()
    }
    window.addEventListener(EVENT_KEY_DOWN, listener)
    onDispose { window.removeEventListener(EVENT_KEY_DOWN, listener) }
}
